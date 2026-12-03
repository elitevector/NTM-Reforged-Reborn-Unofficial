// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blocks.machine;

import com.hbm.blockentity.machine.BlockEntityMachineTrackingRadar;
import com.hbm.blocks.ITickingBlock;
import com.hbm.blocks.ModBlockEntities;
import com.hbm.blocks.multiblock.BlockMultiblockCore;
import com.hbm.capability.ICapabilityBlock;
import com.hbm.capability.MachineCaps;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Satellite tracking radar: 3x3, 10 high, offset 1. The four corner power ports on the bottom layer
 * (TilePortShapes.refinery, makeExtra -> TileEntityProxyCombo().power()) are baked into the multiblock
 * layout table (layout-space.py).
 */
public class MachineTrackingRadar extends BlockMultiblockCore
        implements ITickingBlock, ICapabilityBlock {

    public MachineTrackingRadar(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlockEntityMachineTrackingRadar(pos, state);
    }

    @Override
    public MachineCaps caps() {
        return MachineCaps.of(ModBlockEntities.TRACKING_RADAR).powerIn().fe();
    }
}
