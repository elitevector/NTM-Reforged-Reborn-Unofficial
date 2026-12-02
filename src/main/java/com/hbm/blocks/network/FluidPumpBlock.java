// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blocks.network;

import com.hbm.api.fluidmk2.FluidPipeGraph;
import com.hbm.blockentity.network.BlockEntityFluidPump;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluid;
import org.jspecify.annotations.Nullable;

/**
 * The old single-block flow control pump, deprecated in 1.7.10 master (replaced by the 1x3
 * {@link FlowControlPumpBlock}). Kept registered so existing worlds keep their blocks, but out of
 * the creative tab and without a recipe, and it now does what Bob's deprecated FluidPump does: one
 * pipe node of the pump's fluid type with connections on its two ends only (PortDef at its own
 * position, dir.getRotation(DOWN) and the opposite), so it joins the networks on both sides like a
 * plain pipe. No GUI, no identifier, no redstone. The block entity only carries the fluid type a
 * pre-update pump was set to, so that the node can be typed on the first load after the update.
 */
public class FluidPumpBlock extends FluidDuctBlockBase implements EntityBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public FluidPumpBlock(BlockBehaviour.Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlockEntityFluidPump(pos, state);
    }

    @Override
    protected int nodeMask(BlockState state) {
        Direction facing = state.getValue(FACING);
        return 1 << facing.getClockWise().ordinal() | 1 << facing.getCounterClockWise().ordinal();
    }

    @Override
    public boolean hasFluidContact(
            Level level, BlockPos pos, BlockState state, Direction side, Fluid fluid) {
        return (nodeMask(state) & 1 << side.ordinal()) != 0
                && super.hasFluidContact(level, pos, state, side, fluid);
    }

    /** The pump keeps the type it was set to before the update; nothing can change it now. */
    @Override
    public boolean retypable() {
        return false;
    }

    /**
     * Called by the block entity when its chunk's graph loads: a pump from before the update has no
     * pipe node yet, so it gets one, typed to the fluid the pump was set to.
     */
    public void restoreNode(ServerLevel level, BlockPos pos, BlockState state, @Nullable Fluid type) {
        if (FluidPipeGraph.graphAt(level, pos.asLong()) != null) return;
        createNodes(level, pos, state);
        if (type != null) FluidPipeBlock.retypeNode(level, pos.asLong(), type);
        for (Direction side : Direction.VALUES) ChunkDuctNodes.schedule(level, pos.relative(side));
    }
}
