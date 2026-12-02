// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blockentity.machine;

import com.hbm.blocks.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class BlockEntityMachineCompressorCompact extends BlockEntityMachineCompressor {

    public BlockEntityMachineCompressorCompact(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COMPRESSOR_COMPACT.get(), pos, state);
    }

    @Override
    protected boolean syncMuffled() {
        return false;
    }

    // the compact model is static since upstream df0f1b5a7: no fan, and none of the large compressor's
    // piston animation or sounds
    @Override
    public void tickClient() {}
}
