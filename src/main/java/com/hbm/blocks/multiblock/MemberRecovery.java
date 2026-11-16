// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.blocks.multiblock;

import com.hbm.backport.SubLevelSpace;
import com.hbm.platform.NeoForgeServerEvents;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * backport-fix: BF-142 — assembled multiblocks (PWR, ICF) whose members lost their owner.
 *
 * <p>Which shell belongs to which controller lives only in the per-chunk core index
 * ({@link AssembledMembers}), saved with the chunk. In 1.7.10 every shell had a tile entity with
 * the controller's coordinates; ntm-next dropped those. When a chunk comes back without its index
 * (seen on a player's server: none of the region's chunks had any NTM data), the controller still
 * believes it is assembled, but its ports answer nothing (the reactor's hot coolant stays inside,
 * nothing comes in) and breaking a shell no longer takes the structure apart.
 *
 * <p>The structure itself still says whose it is: the shells stand where the assembly put them,
 * behind their controller. So
 *
 * <ul>
 *   <li>a controller that loads assembled checks its shells once all of their chunks are in
 *       ({@link #onLoad}): an intact structure is claimed again, a broken one is taken apart, as
 *       breaking a part does;
 *   <li>a member that finds no owner (a port asked for its capability, a shell broken) walks the
 *       shells to its controller and has it do the same ({@link #request}).
 * </ul>
 *
 * <p>Both run from the server tick, never inside a chunk load or a capability lookup.
 */
public final class MemberRecovery {

    /** A controller that can check its assembled structure against the core index. */
    public interface Owner {

        /**
         * The assembled controller at {@code pos} walks its shells: when the structure is whole,
         * every shell is (again) claimed by it; when a part is missing or fell back to its own
         * block, the structure is taken apart. Does nothing when it isn't assembled.
         */
        void reclaim(ServerLevel level, BlockPos pos);
    }

    /** How a member finds its controller by the shape of the structure. */
    public record Walk(
            Predicate<BlockState> inner, BiPredicate<BlockState, Direction> controllerFacing) {}

    private static final int RETRY_TICKS = 0x64;
    private static final int MAX_WALK = 4096;

    private static final Map<ServerLevel, Map<BlockPos, @Nullable BoundingBox>> CONTROLLERS =
            new WeakHashMap<>();
    private static final Map<ServerLevel, Map<BlockPos, Walk>> MEMBERS = new WeakHashMap<>();
    private static final Map<ServerLevel, Long2LongOpenHashMap> NOT_FOUND = new WeakHashMap<>();

    private MemberRecovery() {}

    public static void init() {
        NeoForgeServerEvents.onServerTickPost(MemberRecovery::tick);
        NeoForgeServerEvents.onServerStopping(
                server -> {
                    CONTROLLERS.clear();
                    MEMBERS.clear();
                    NOT_FOUND.clear();
                });
    }

    /**
     * The controller's block entity joined the level (clearRemoved) assembled, with the bounds of
     * its members as saved. On a contraption {@link com.hbm.backport.SubLevelRebuild} does this.
     */
    public static void onLoad(BlockEntity be, @Nullable BoundingBox members) {
        if (!(be.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = be.getBlockPos().immutable();
        if (SubLevelSpace.inSubLevel(level, pos.getX(), pos.getZ())) return;
        CONTROLLERS.computeIfAbsent(level, l -> new HashMap<>()).put(pos, members);
    }

    /**
     * A member at {@code member} has no owner in the core index: find its controller by walking
     * the shells (on the next server tick) and let it reclaim or take the structure apart.
     */
    public static void request(ServerLevel level, BlockPos member, Walk walk) {
        long now = level.getGameTime();
        Long2LongOpenHashMap missed = NOT_FOUND.get(level);
        if (missed != null && now - missed.getOrDefault(member.asLong(), Long.MIN_VALUE / 2) < RETRY_TICKS)
            return;
        MEMBERS.computeIfAbsent(level, l -> new HashMap<>()).putIfAbsent(member.immutable(), walk);
    }

    private static void tick(MinecraftServer server) {
        if (!CONTROLLERS.isEmpty()) {
            for (var byLevel : List.copyOf(CONTROLLERS.entrySet())) {
                ServerLevel level = byLevel.getKey();
                for (var entry : List.copyOf(byLevel.getValue().entrySet())) {
                    BlockPos pos = entry.getKey();
                    if (!loaded(level, pos.getX(), pos.getZ(), pos.getX(), pos.getZ())) {
                        byLevel.getValue().remove(pos);
                        continue;
                    }
                    BoundingBox box = entry.getValue();
                    if (box != null
                            && !loaded(level, box.minX(), box.minZ(), box.maxX(), box.maxZ()))
                        continue;
                    byLevel.getValue().remove(pos);
                    reclaim(level, pos);
                }
            }
            CONTROLLERS.values().removeIf(Map::isEmpty);
        }
        if (!MEMBERS.isEmpty()) {
            for (var byLevel : List.copyOf(MEMBERS.entrySet())) {
                ServerLevel level = byLevel.getKey();
                Map<BlockPos, Walk> due = byLevel.getValue();
                MEMBERS.remove(level);
                Set<BlockPos> done = new HashSet<>();
                for (var entry : due.entrySet()) {
                    BlockPos member = entry.getKey();
                    if (null != AssembledMembers.owner(level, member)) continue;
                    BlockPos controller = walk(level, member, entry.getValue());
                    if (controller == null) {
                        NOT_FOUND.computeIfAbsent(level, l -> new Long2LongOpenHashMap())
                                .put(member.asLong(), level.getGameTime());
                        continue;
                    }
                    if (done.add(controller)) reclaim(level, controller);
                }
            }
        }
        if (!NOT_FOUND.isEmpty()) {
            for (var byLevel : NOT_FOUND.entrySet()) {
                long now = byLevel.getKey().getGameTime();
                byLevel.getValue().values().removeIf((long at) -> now - at >= RETRY_TICKS);
            }
            NOT_FOUND.values().removeIf(Long2LongOpenHashMap::isEmpty);
        }
    }

    private static void reclaim(ServerLevel level, BlockPos controller) {
        if (level.getBlockState(controller).getBlock() instanceof Owner owner)
            owner.reclaim(level, controller);
    }

    private static boolean loaded(ServerLevel level, int minX, int minZ, int maxX, int maxZ) {
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) == null) return false;
            }
        }
        return true;
    }

    /**
     * The controller of the structure around {@code start}: walks the inner shells from it (only
     * through loaded chunks) and returns the controller that stands next to one of them, facing
     * away from it — the cell behind a controller is where its assembly starts.
     */
    public static @Nullable BlockPos walk(ServerLevel level, BlockPos start, Walk walk) {
        Set<BlockPos> seen = new LinkedHashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        seen.add(start);
        open.add(start);
        while (!open.isEmpty() && seen.size() <= MAX_WALK) {
            BlockPos at = open.poll();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos candidate = at.relative(side);
                if (!level.hasChunkAt(candidate)) continue;
                if (walk.controllerFacing().test(level.getBlockState(candidate), side))
                    return candidate;
            }
            for (Direction side : Direction.values()) {
                BlockPos next = at.relative(side);
                if (!level.hasChunkAt(next) || seen.contains(next)) continue;
                if (walk.inner().test(level.getBlockState(next))) {
                    seen.add(next);
                    open.add(next);
                }
            }
        }
        return null;
    }
}
