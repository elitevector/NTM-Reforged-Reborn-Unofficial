// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blockentity.network;

import com.hbm.blockentity.GraphResident;
import com.hbm.blocks.ModBlockEntities;
import com.hbm.blocks.network.CableConductorBlockBase;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import com.hbm.backport.BlockEntityCompat;

/**
 * Block entity of the deprecated red copper diode. In 1.7.10 master TileEntityDiode is an empty
 * TileEntityCableBaseNT: the diode is a cable. Here the block entity only gives a diode from an old
 * world its cable node on load (a pre-update diode was an endpoint and has none); the old limit,
 * priority and buffered stock in its NBT are no longer read.
 */
public class BlockEntityCableDiode extends BlockEntityCompat implements GraphResident {

    public BlockEntityCableDiode(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CABLE_DIODE.get(), pos, state);
    }

    @Override
    public void onGraphLoad(ServerLevel server) {
        CableConductorBlockBase.mintNode(
                server, worldPosition, getBlockState(), CableConductorBlockBase.OPEN_ALL);
    }
}
