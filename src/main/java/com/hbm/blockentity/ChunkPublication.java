// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blockentity;

import com.hbm.api.fluidmk2.FlushIndex;
import com.hbm.api.fluidmk2.IFluidHandlerMK2;
import com.hbm.blocks.multiblock.AssembledMembers;
import com.hbm.blocks.network.FluidPipeBlock;
import com.hbm.handler.UnstableFuses;
import com.hbm.platform.NeoForgeServerEvents;
import com.hbm.uninos.graph.LevelNodeGraph;
import com.hbm.uninos.graph.PhysicalGraph;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;

public final class ChunkPublication {

    private static final List<Loading> LOADING = new ArrayList<>(2);
    private static final List<LevelChunk> RISEN = new ArrayList<>();

    /**
     * backport-fix: BF-154 depth of LevelChunk.runPostLoad on the server thread. That runs in the
     * chunk's FULL task before the block-entity window above: block entities saved in the chunk are
     * created there, and their clearRemoved (an RBMK column refreshing the loader below it) redrew
     * neighbouring connectors with Level.setBlock. With Sable the block-change hook read a
     * neighbouring chunk with a loading getChunk and the server thread parked until the watchdog.
     */
    private static int postLoads;

    private ChunkPublication() {}

    public static void enterPostLoad() {
        postLoads++;
    }

    public static void leavePostLoad() {
        if (postLoads > 0) postLoads--;
    }

    /** backport-fix: BF-154 true while a chunk's saved block entities are being created. */
    public static boolean postLoading() {
        return postLoads > 0;
    }

    public static void init() {
        NeoForgeServerEvents.onServerStopping(
                server -> {
                    LOADING.clear();
                    RISEN.clear();
                    postLoads = 0;
                });
        NeoForgeServerEvents.onServerTickPost(server -> closeOrphans()); // backport-fix: BF-161
    }

    /**
     * backport-fix: BF-161 a chunk opened in {@link #enter} and never closed. Vanilla's FULL task runs
     * registerAllBlockEntitiesAfterLevelLoad and registerTickContainerInLevel back to back, so on the
     * ground an entry lives inside one call. Sable loads the plot chunks of physics builds itself and
     * only the first runs: the entry stayed for good, so loadingAny held every connector redraw of the
     * level back (fittings stuck after a pipe or cable was broken) and the block entities of the plot
     * chunk never joined their graphs (a barrel feeding nothing after a reload). Whatever is still
     * open at the end of a tick is such an orphan: it is published here as registered would have.
     */
    private static void closeOrphans() {
        if (LOADING.isEmpty()) return;
        for (Loading entry : LOADING.toArray(new Loading[0x0])) {
            if (entry.level.getChunkSource().getChunkNow(entry.chunk.getPos().x, entry.chunk.getPos().z)
                    == entry.chunk) {
                registered(entry.level, entry.chunk);
            } else {
                LOADING.remove(entry);
            }
        }
    }

    private static final class Loading {
        final ServerLevel level;
        final LevelChunk chunk;
        boolean registering = true;

        Loading(ServerLevel level, LevelChunk chunk) {
            this.level = level;
            this.chunk = chunk;
        }
    }

    public static void enter(ServerLevel level, LevelChunk chunk) {
        LOADING.add(new Loading(level, chunk));
        level.getChunkSource().clearCache();
    }

    public static void abandon(LevelChunk chunk) {
        Loading entry = entry(chunk);
        if (entry != null) LOADING.remove(entry);
    }

    public static void registered(ServerLevel level, LevelChunk chunk) {
        Loading entry = entry(chunk);
        if (entry == null) return;
        entry.registering = false;
        try {
            for (BlockEntity be : List.copyOf(chunk.getBlockEntities().values())) {
                if (!be.isRemoved()) graphLoad(level, be);
            }
            level.hbm$publishedChunks().add(chunk.getPos().toLong());
            promoteNow(level, chunk);
        } finally {
            LOADING.remove(entry);
        }
    }

    public static @Nullable LevelChunk loading(ServerLevel level, int x, int z) {
        for (int i = LOADING.size() - 1; i >= 0; i--) {
            Loading entry = LOADING.get(i);
            ChunkPos pos = entry.chunk.getPos();
            if (entry.level == level && pos.x == x && pos.z == z) return entry.chunk;
        }
        return null;
    }

    public static @Nullable LevelChunk loading(ChunkHolder holder) {
        if (LOADING.isEmpty()) return null;
        ChunkAccess latest = holder.getLatestChunk();
        LevelChunk chunk =
                latest instanceof ImposterProtoChunk imposter
                        ? imposter.getWrapped()
                        : latest instanceof LevelChunk full ? full : null;
        return chunk != null && entry(chunk) != null ? chunk : null;
    }

    // backport-fix: BF-097 whether any chunk of this level is inside its load-time publication (its FULL task)
    public static boolean loadingAny(ServerLevel level) {
        for (int i = LOADING.size() - 1; i >= 0; i--) if (LOADING.get(i).level == level) return true;
        return false;
    }

    public static boolean publishing(ServerLevel level, BlockPos pos) {
        Loading entry = entry(level, pos);
        return entry != null && !entry.registering;
    }

    public static void added(ServerLevel level, BlockEntity be) {
        UnstableFuses.onBlockLoad(level, be);
        if (be instanceof GraphResident) GraphResident.attach(level, be);
        if (be instanceof IFluidHandlerMK2 handler) {
            handler.forEachTank(tank -> tank.bindOwner(be));
            FluidPipeBlock.scheduleConnections(be);
        }
        Loading entry = entry(level, be.getBlockPos());
        if (entry == null || !entry.registering) graphLoad(level, be);
    }

    private static void graphLoad(ServerLevel level, BlockEntity be) {
        if (be instanceof GraphResident resident) resident.onGraphLoad(level);
        be.getBlockState().getBlock().hbm$blockEntityLoaded(level, be);
        if (be instanceof GraphResident) PhysicalGraph.refreshAround(level, be.getBlockPos());
    }

    public static void risen(LevelChunk chunk) {
        RISEN.add(chunk);
    }

    public static void settle(ServerLevel level) {
        if (RISEN.isEmpty()) return;
        List<LevelChunk> risen = null;
        for (int i = RISEN.size() - 1; i >= 0; i--) {
            if (RISEN.get(i).getLevel() != level) continue;
            if (risen == null) risen = new ArrayList<>();
            risen.add(RISEN.remove(i));
        }
        if (risen == null) return;
        level.getChunkSource().clearCache();
        for (int i = risen.size() - 1; i >= 0; i--) {
            LevelChunk chunk = risen.get(i);
            if (chunk.getFullStatus().isOrAfter(FullChunkStatus.FULL)) promote(level, chunk);
        }
    }

    public static void promote(ServerLevel level, LevelChunk chunk) {
        if (level.hbm$publishedChunks().add(chunk.getPos().toLong())) promoteNow(level, chunk);
    }

    public static void demote(ServerLevel level, ChunkPos pos) {
        level.hbm$publishedChunks().remove(pos.toLong());
    }

    private static void promoteNow(ServerLevel level, LevelChunk chunk) {
        LongOpenHashSet members = AssembledMembers.declareIn(level, chunk);
        LevelNodeGraph.onChunkFull(level, chunk);
        FlushIndex.onChunkFull(level, chunk);
        if (members != null) AssembledMembers.check(level, members);
    }

    private static @Nullable Loading entry(LevelChunk chunk) {
        for (int i = LOADING.size() - 1; i >= 0; i--) {
            if (LOADING.get(i).chunk == chunk) return LOADING.get(i);
        }
        return null;
    }

    private static @Nullable Loading entry(ServerLevel level, BlockPos pos) {
        if (LOADING.isEmpty()) return null;
        int x = SectionPos.blockToSectionCoord(pos.getX());
        int z = SectionPos.blockToSectionCoord(pos.getZ());
        for (int i = LOADING.size() - 1; i >= 0; i--) {
            Loading entry = LOADING.get(i);
            ChunkPos at = entry.chunk.getPos();
            if (entry.level == level && at.x == x && at.z == z) return entry;
        }
        return null;
    }

    public static SignalGetter signals(ServerLevel level, BlockPos origin) {
        ChunkHolder holder =
                level.getChunkSource().chunkMap.getUpdatingChunkIfPresent(ChunkPos.asLong(origin));
        return new Signals(level, holder.getLatestChunk());
    }

    private record Signals(ServerLevel level, ChunkAccess owner) implements SignalGetter {
        private @Nullable ChunkAccess chunk(BlockPos pos) {
            int x = pos.getX() >> 4, z = pos.getZ() >> 4;
            if (owner.getPos().x == x && owner.getPos().z == z) return owner;
            ChunkHolder holder =
                    level.getChunkSource().chunkMap.getUpdatingChunkIfPresent(ChunkPos.asLong(x, z));
            return holder == null ? null : holder.getChunkIfPresentUnchecked(ChunkStatus.FEATURES);
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            ChunkAccess chunk = chunk(pos);
            return chunk == null ? Blocks.AIR.defaultBlockState() : chunk.getBlockState(pos);
        }

        @Override
        public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
            ChunkAccess chunk = chunk(pos);
            return chunk == null ? null : chunk.getBlockEntity(pos);
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return level.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return level.getMinBuildHeight();
        }
    }
}
