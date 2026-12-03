// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blockentity;

import com.hbm.blocks.ModBlockEntities;
import com.hbm.entity.ModEntities;
import com.hbm.entity.mob.EntityUndeadSoldier;
import com.hbm.explosion.vanillant.ExplosionVNT;
import com.hbm.explosion.vanillant.standard.ExplosionEffectWeapon;
import com.hbm.items.EnumSecretType;
import com.hbm.items.ModItems;
import com.hbm.platform.NeoForgePlatform;
import com.hbm.util.EnumUtil;
import com.hbm.util.TickPhase;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.hbm.backport.storage.ValueInput;
import com.hbm.backport.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import com.hbm.backport.BlockEntityCompat;

public final class BlockEntityDungeonSpawner extends BlockEntityCompat {

    private int phase;
    private int timer;
    private SpawnerType type = SpawnerType.SPIRE;

    public BlockEntityDungeonSpawner(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NTM_DUNGEON_SPAWNER.get(), pos, state);
    }

    public static void tick(
            Level level, BlockPos pos, BlockState state, BlockEntityDungeonSpawner be) {
        be.serverTick((ServerLevel) level);
    }

    /// SPIRE ///

    private static boolean canAdvanceAberrator(BlockEntityDungeonSpawner spawner) {
        ServerLevel level = (ServerLevel) spawner.getLevel();
        BlockPos pos = spawner.getBlockPos();
        if (level.getDifficulty().getId() == 0) return false;
        if (spawner.phase == 0) {
            return TickPhase.every(spawner, 20)
                    && !level.getEntitiesOfClass(Player.class, legacyPlayerBox(pos, 20, 10))
                            .isEmpty();
        }
        if (spawner.phase < 3) {
            return TickPhase.every(spawner, 20)
                    && spawner.timer >= 60
                    && level.getEntitiesOfClass(EntityUndeadSoldier.class, legacySoldierBox(pos))
                            .isEmpty();
        }
        return false;
    }

    private static void runAberrator(BlockEntityDungeonSpawner spawner) {
        ServerLevel level = (ServerLevel) spawner.getLevel();
        BlockPos pos = spawner.getBlockPos();
        if ((spawner.phase == 1 || spawner.phase == 2) && spawner.timer == 0) {
            spawnSoldierRing(level, pos, 10D);
        }
        if (spawner.phase > 2) {
            BlockPos holderPos = pos.above(18);
            if (level.getBlockEntity(holderPos) instanceof BlockEntitySkeletonHolder holder) {
                ItemStack reward =
                        level.getRandom().nextInt(5) == 0
                                ? ModItems.ITEM_SECRET.stack(EnumSecretType.ABERRATOR)
                                : new ItemStack(ModItems.CLAY_TABLET_1);
                holder.item = reward;
                holder.setChanged();
                BlockState state = level.getBlockState(holderPos);
                level.sendBlockUpdated(holderPos, state, state, Block.UPDATE_CLIENTS);
            }
            level.setBlockAndUpdate(pos, Blocks.OBSIDIAN.defaultBlockState());
        }
    }

    /// ALTAR ///

    private static boolean canAdvanceAltar(BlockEntityDungeonSpawner spawner) {
        ServerLevel level = (ServerLevel) spawner.getLevel();
        BlockPos pos = spawner.getBlockPos();
        if (level.getDifficulty().getId() == 0) return false;
        if (spawner.phase == 0) {
            return !level.getEntitiesOfClass(Player.class, altarPlayerBox(pos, 100, 20)).isEmpty();
        }
        if (spawner.phase == 2) {
            return !level.getEntitiesOfClass(Player.class, altarPlayerBox(pos, 25, 15)).isEmpty();
        }
        return false;
    }

    private static void runAltar(BlockEntityDungeonSpawner spawner) {
        ServerLevel level = (ServerLevel) spawner.getLevel();
        BlockPos pos = spawner.getBlockPos();
        BlockPos pedestalPos = pos.above();

        if (spawner.phase == 1) {
            if (level.getBlockEntity(pedestalPos) instanceof BlockEntityPedestal pedestal) {
                pedestal.item =
                        ModItems.ITEM_SECRET.stack(
                                level.getRandom().nextBoolean()
                                        ? EnumSecretType.FOLLY
                                        : EnumSecretType.ABERRATOR);
                pedestal.setChanged();
                BlockState state = level.getBlockState(pedestalPos);
                level.sendBlockUpdated(pedestalPos, state, state, Block.UPDATE_CLIENTS);

                spawner.phase++;
                level.blockEntityChanged(pos);
                return;
            }
        }

        if (spawner.phase == 3) {
            if (level.getBlockEntity(pedestalPos) instanceof BlockEntityPedestal pedestal) {
                // the bait vanishes once a player gets close, as upstream
                pedestal.item = ItemStack.EMPTY;
                pedestal.setChanged();
                BlockState state = level.getBlockState(pedestalPos);
                level.sendBlockUpdated(pedestalPos, state, state, Block.UPDATE_CLIENTS);

                ExplosionVNT vnt =
                        new ExplosionVNT(
                                level,
                                pos.getX() + 0.5,
                                pos.getY() + 2.5,
                                pos.getZ() + 0.5,
                                3F);
                vnt.setSFX(new ExplosionEffectWeapon(5, 1F, 0.5F));
                vnt.explode();

                spawnSoldierRing(level, pos, 5D);
            }

            level.setBlockAndUpdate(pos, Blocks.OBSIDIAN.defaultBlockState());
        }
    }

    // ten undead soldiers on a ring around the spawner, each tries y - 3 .. y + 3
    private static void spawnSoldierRing(ServerLevel level, BlockPos pos, double radius) {
        double x = radius;
        double z = 0D;
        double cos = Math.cos(Math.PI / 5D);
        double sin = Math.sin(Math.PI / 5D);
        for (int i = 0; i < 10; i++) {
            EntityUndeadSoldier soldier = ModEntities.UNDEAD_SOLDIER.get().create(level);
            if (soldier == null) break;
            for (int retry = 0; retry < 7; retry++) {
                soldier.moveTo(
                        pos.getX() + 0.5D + x,
                        pos.getY() - 3D + retry,
                        pos.getZ() + 0.5D + z,
                        i * 36F,
                        0F);
                if (soldier.canSpawnAtCurrentPosition()) {
                    NeoForgePlatform.finalizeSpawn(
                            soldier,
                            level,
                            level.getCurrentDifficultyAt(soldier.blockPosition()),
                            MobSpawnType.EVENT,
                            null);
                    level.addFreshEntity(soldier);
                    break;
                }
            }
            double previousX = x;
            x = x * cos + z * sin;
            z = z * cos - previousX * sin;
        }
    }

    // AxisAlignedBB.getBoundingBox(x, y + 2, z, x + 1, y + 3, z + 1).expand(r, v, r)
    private static AABB altarPlayerBox(BlockPos pos, int radius, int vertical) {
        return new AABB(
                pos.getX() - radius,
                pos.getY() + 2 - vertical,
                pos.getZ() - radius,
                pos.getX() + 1 + radius,
                pos.getY() + 3 + vertical,
                pos.getZ() + 1 + radius);
    }

    private static AABB legacyPlayerBox(BlockPos pos, int radius, int vertical) {
        return new AABB(
                pos.getX() - radius,
                pos.getY() - vertical,
                pos.getZ() - radius,
                pos.getX() + 1 + radius,
                pos.getY() - 2 + vertical,
                pos.getZ() + 1 + radius);
    }

    // AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y - 2, z + 1).expand(50, 20, 50)
    private static AABB legacySoldierBox(BlockPos pos) {
        return new AABB(
                pos.getX() - 50,
                pos.getY() - 20,
                pos.getZ() - 50,
                pos.getX() + 51,
                pos.getY() + 18,
                pos.getZ() + 51);
    }

    private void serverTick(ServerLevel level) {
        type.phase.accept(this);
        if (type.phaseCondition.test(this)) {
            phase++;
            timer = 0;
            level.blockEntityChanged(worldPosition);
        } else {
            timer++;
            if (timer <= 60) level.blockEntityChanged(worldPosition);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("phase", phase);
        output.putInt("timer", timer);
        output.putByte("type", (byte) type.ordinal());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        phase = input.getIntOr("phase", 0);
        timer = input.getIntOr("timer", 0);
        type = SpawnerType.byOrdinal(input.getByteOr("type", (byte) 0));
    }

    private enum SpawnerType {
        SPIRE(
                BlockEntityDungeonSpawner::canAdvanceAberrator,
                BlockEntityDungeonSpawner::runAberrator),
        ALTAR(BlockEntityDungeonSpawner::canAdvanceAltar, BlockEntityDungeonSpawner::runAltar);

        private final Predicate<BlockEntityDungeonSpawner> phaseCondition;
        private final Consumer<BlockEntityDungeonSpawner> phase;

        SpawnerType(
                Predicate<BlockEntityDungeonSpawner> phaseCondition,
                Consumer<BlockEntityDungeonSpawner> phase) {
            this.phaseCondition = phaseCondition;
            this.phase = phase;
        }

        private static SpawnerType byOrdinal(int ordinal) {
            return EnumUtil.grabEnumSafely(SpawnerType.class, ordinal);
        }
    }
}
