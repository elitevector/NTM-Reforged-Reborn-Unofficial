// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blocks.machine;

import com.hbm.blockentity.machine.BlockEntityLaunchpadLambda;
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
 * Lambda-98 launch pad: 15x15 silo, 3 high. The footprint and the five ports on the front edge
 * (one block up, facing forward) are baked into the multiblock layout table.
 */
public class LaunchpadLambda extends BlockMultiblockCore implements ITickingBlock, ICapabilityBlock {
    public LaunchpadLambda(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlockEntityLaunchpadLambda(pos, state);
    }

    @Override
    public MachineCaps caps() {
        return MachineCaps.of(ModBlockEntities.LAUNCHPAD_LAMBDA).powerIn().fluidIn().items().fe();
    }
}
