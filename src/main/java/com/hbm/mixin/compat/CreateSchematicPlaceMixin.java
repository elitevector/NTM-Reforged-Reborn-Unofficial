// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.mixin.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * backport-fix: BF-143 — Create's schematicannon sets every block with flags 18
 * (BlockHelper.placeSchematicBlock: clients only, known shape), so no shapes are worked out:
 * NTM cables, pipes and the like keep the arms the schematic had and the blocks already in the
 * world never reach out to the new one. After an NTM block (hbm or an addon) is placed this way,
 * it and its neighbours take the shape a normal placement gives them. The power and fluid graphs
 * join either way; only the block shapes were wrong.
 */
@Mixin(targets = "com.simibubi.create.foundation.utility.BlockHelper", remap = false)
public abstract class CreateSchematicPlaceMixin {

    @Inject(method = "placeSchematicBlock", at = @At("RETURN"))
    private static void hbm$settleShape(
            Level level,
            BlockState state,
            BlockPos target,
            ItemStack stack,
            @Nullable CompoundTag data,
            CallbackInfo ci) {
        if (level.isClientSide()) return;
        BlockState placed = level.getBlockState(target);
        if (!BuiltInRegistries.BLOCK.getKey(placed.getBlock()).getNamespace().startsWith("hbm"))
            return;
        hbm$shapeLikeAHandPlacedBlock(level, target, placed);
    }

    @Unique
    private static void hbm$shapeLikeAHandPlacedBlock(Level level, BlockPos pos, BlockState placed) {
        BlockState shaped = Block.updateFromNeighbourShapes(placed, level, pos);
        if (shaped != placed) level.setBlock(pos, shaped, 0x2);
        shaped.updateNeighbourShapes(level, pos, Block.UPDATE_CLIENTS);
    }
}
