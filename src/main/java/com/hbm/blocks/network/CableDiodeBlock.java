// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blocks.network;

import com.hbm.blockentity.network.BlockEntityCableDiode;
import com.hbm.blocks.CapabilityDependentShape;
import com.hbm.uninos.graph.PhysicalGraph;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import com.hbm.backport.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import com.hbm.backport.Orientation;
import org.jspecify.annotations.Nullable;

/**
 * The red copper diode, deprecated in 1.7.10 master (replaced by the {@link NetworkSeparatorBlock}).
 * Kept registered so existing worlds keep their blocks, but out of the creative tab and without a
 * recipe, and it now is what Bob's deprecated CableDiode is: TileEntityDiode extends
 * TileEntityCableBaseNT, a plain cable connecting on all six sides. No GUI, no limit, no priority,
 * no tools. The facing and the arm properties stay for the model and for saved block states.
 */
public class CableDiodeBlock extends CableConductorBlockBase
        implements CapabilityDependentShape, EntityBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

    public CableDiodeBlock(BlockBehaviour.Properties props) {
        super(CapabilityDependentShape.deferShapeToFullChunk(props));
        BlockState def = stateDefinition.any().setValue(FACING, Direction.NORTH);
        for (Direction dir : Direction.VALUES) def = def.setValue(connectionFor(dir), false);
        registerDefaultState(def);
    }

    public static BooleanProperty connectionFor(Direction dir) {
        return PipeBlock.PROPERTY_BY_DIRECTION.get(dir);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(
                FACING,
                BlockStateProperties.NORTH,
                BlockStateProperties.EAST,
                BlockStateProperties.SOUTH,
                BlockStateProperties.WEST,
                BlockStateProperties.UP,
                BlockStateProperties.DOWN);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state =
                defaultBlockState()
                        .setValue(FACING, ctx.getNearestLookingDirection().getOpposite());
        for (Direction dir : Direction.VALUES) {
            BlockPos npos = ctx.getClickedPos().relative(dir);
            state =
                    state.setValue(
                            connectionFor(dir),
                            PhysicalGraph.powerContact(ctx.getLevel(), npos, dir.getOpposite()));
        }
        return state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState result = state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        for (Direction dir : Direction.VALUES) {
            result =
                    result.setValue(
                            connectionFor(rotation.rotate(dir)),
                            state.getValue(connectionFor(dir)));
        }
        return result;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState result = state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
        for (Direction dir : Direction.VALUES) {
            result =
                    result.setValue(
                            connectionFor(mirror.mirror(dir)), state.getValue(connectionFor(dir)));
        }
        return result;
    }

    @Override
    protected BlockState updateShape(
            BlockState state,
            LevelReader level,
            ScheduledTickAccess ticks,
            BlockPos pos,
            Direction dir,
            BlockPos neighbourPos,
            BlockState neighbourState,
            RandomSource random) {
        boolean joins = PhysicalGraph.powerContact(level, pos.relative(dir), dir.getOpposite());
        if (level.isClientSide())
            return PhysicalGraph.predictArm(state, connectionFor(dir), neighbourState, joins);
        return state.setValue(connectionFor(dir), joins);
    }

    @Override
    protected void neighborChanged(
            BlockState state,
            Level level,
            BlockPos pos,
            Block block,
            @Nullable Orientation orientation,
            boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        if (level instanceof ServerLevel sl) {
            PhysicalGraph.redraw(state, sl, pos);
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlockEntityCableDiode(pos, state);
    }
}
