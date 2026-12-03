// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.util;

import com.hbm.blocks.ModBlocks;
import com.hbm.blocks.generic.BlockMetalFence;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Bullet block hitscan (1.7.10 HitscanUtil.BULLET_COLLISION).
 * <br>DE keeps vanilla's Level.clip block traversal and only swaps the per-block shape:
 * iron bars, steel grates and post-less metal fence segments are skipped, fences only
 * collide with their 0.25x0.25 post (full block height, like 1.7.10).
 *
 * @author hbm
 */
public class HitscanUtil {

    /** 1.7.10 fence post bounds: 0.375-0.625 on X/Z, 0-1 on Y. */
    public static final VoxelShape FENCE_POST = Shapes.box(0.375D, 0D, 0.375D, 0.625D, 1D, 0.625D);

    /** Block raytrace with bullet collision rules, null on a miss (like func_147447_a). */
    @Nullable
    public static BlockHitResult hitscanBullet(
            Level level, Vec3 start, Vec3 end, @Nullable Entity entity) {
        BlockHitResult hit = level.clip(new BulletClipContext(start, end, entity));
        return hit.getType() != HitResult.Type.MISS ? hit : null;
    }

    /** Shape a bullet collides with, given the block's normal collider shape. */
    public static VoxelShape getBulletShape(
            BlockState state, BlockGetter level, BlockPos pos, VoxelShape collider) {

        boolean canCollide = true;

        if (state.is(Blocks.IRON_BARS)) canCollide = false;
        if (state.is(ModBlocks.STEEL_GRATE.get())) canCollide = false;
        if (state.is(ModBlocks.STEEL_GRATE_WIDE.get())) canCollide = false;
        if (state.getBlock() instanceof BlockMetalFence fence && !fence.hasPost(state))
            canCollide = false;

        // requiresBoundingBox = true: no collision box, no hit
        if (!canCollide || collider.isEmpty()) return Shapes.empty();

        // all fences with a 0.25x0.25 post
        if (state.is(BlockTags.FENCES) || state.getBlock() instanceof BlockMetalFence)
            return FENCE_POST;

        return collider;
    }

    public static class BulletClipContext extends ClipContext {

        public BulletClipContext(Vec3 from, Vec3 to, @Nullable Entity entity) {
            super(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity);
        }

        @Override
        public VoxelShape getBlockShape(BlockState state, BlockGetter level, BlockPos pos) {
            return getBulletShape(state, level, pos, super.getBlockShape(state, level, pos));
        }
    }
}
