// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blocks.network;

import com.hbm.api.fluidmk2.FluidPipeGraph;
import com.hbm.api.fluidmk2.PipeData;
import com.hbm.blockentity.network.BlockEntityPipeAnchor;
import com.hbm.interfaces.ILookOverlay;
import com.hbm.inventory.fluid.NTMFluidProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.jspecify.annotations.Nullable;

/**
 * 1.7.10 master ExhaustPipeAnchor / TileEntityPipeExhaustAnchor: an anchor of the exhaust
 * network. Like the exhaust ducts it sits in all three smoke networks at once, connects only on
 * its back face and only to smoke; wrench links are made in all three smoke graphs.
 */
public class ExhaustPipeAnchorBlock extends FluidPipeAnchorBlock {

    public ExhaustPipeAnchorBlock(Properties props) {
        super(props);
    }

    @Override
    public boolean retypable() {
        return false;
    }

    @Override
    public boolean hasFluidContact(
            Level level, BlockPos pos, BlockState state, Direction side, Fluid fluid) {
        return side == state.getValue(FACING).getOpposite() && FluidPipeGraph.isSmoke(fluid);
    }

    @Override
    protected void createNodes(ServerLevel level, BlockPos pos, BlockState state) {
        for (Fluid smoke : FluidPipeGraph.smokes()) {
            FluidPipeGraph.get(level, smoke)
                    .addNode(pos.asLong(), new PipeData(smoke), nodeMask(state));
        }
    }

    @Override
    protected void destroyNodes(ServerLevel level, BlockPos pos) {
        for (Fluid smoke : FluidPipeGraph.smokes()) {
            FluidPipeGraph.get(level, smoke).removeNode(pos.asLong());
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlockEntityPipeAnchor.Exhaust(pos, state);
    }

    @Override
    public void buildLookOverlay(Level level, BlockPos pos, ILookOverlay.LookInfo info) {
        info.title(getName().getString(), 0xffff00, 0x404000);
        for (Fluid smoke : FluidPipeGraph.smokes()) {
            info.line(NTMFluidProperties.getDisplayName(smoke).getString());
        }
    }
}
