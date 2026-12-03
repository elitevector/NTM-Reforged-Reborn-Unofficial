// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blocks.generic;

import com.hbm.blockentity.BlockEntityPedestal;
import com.hbm.blocks.ModBlocks;
import com.hbm.itempool.ItemPool;
import com.hbm.itempool.ItemPools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import com.hbm.backport.compat.BlockCompat;

public class BlockRedBrick extends BlockCompat {
    // 0-5 front face, 6 plain; 1.7.10 meta 15 is the hidden brick a corrupted bullet opens
    public static final IntegerProperty FACE = IntegerProperty.create("face", 0, 15);
    public static final int HIDDEN = 15;

    public BlockRedBrick(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(
                        FACE, context.getNearestLookingDirection().getOpposite().get3DDataValue());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        int face = state.getValue(FACE);
        return face >= 6
                ? state
                : state.setValue(
                        FACE, rotation.rotate(Direction.from3DDataValue(face)).get3DDataValue());
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        int face = state.getValue(FACE);
        return face >= 6
                ? state
                : state.rotate(mirror.getRotation(Direction.from3DDataValue(face)));
    }

    /** True for the hidden brick (1.7.10 brick_red meta 15). */
    public static boolean isHidden(BlockState state) {
        return state.is(ModBlocks.BRICK_RED.get()) && state.getValue(FACE) == HIDDEN;
    }

    private static void brick(Level world, int x, int y, int z) {
        world.setBlock(
                new BlockPos(x, y, z),
                ModBlocks.BRICK_RED.get().defaultBlockState().setValue(FACE, 6),
                Block.UPDATE_ALL);
    }

    /** dir: the direction the bullet travelled (opposite of the face hit). */
    public static void buildShaft(Level world, int x, int y, int z, Direction dir) {

        int vOff = 12;
        x += dir.getStepX() * 4;
        y -= vOff;
        z += dir.getStepZ() * 4;

        int size = 9;
        int height = 15;
        int width = size / 2;

        // Outer Edges, top and bottom
        for (int i = -width; i <= width; i++) {
            brick(world, x + i, y, z + width);
            brick(world, x + i, y, z - width);
            brick(world, x + width, y, z + i);
            brick(world, x - width, y, z + i);
            brick(world, x + i, y + height - 1, z + width);
            brick(world, x + i, y + height - 1, z - width);
            brick(world, x + width, y + height - 1, z + i);
            brick(world, x - width, y + height - 1, z + i);
        }

        for (int i = 1; i <= height - 2; i++) {
            // Outer edges, sides
            brick(world, x + width, y + i, z + width);
            brick(world, x + width, y + i, z - width);
            brick(world, x - width, y + i, z + width);
            brick(world, x - width, y + i, z - width);

            // Walls
            for (int j = -width + 1; j <= width - 1; j++) {
                if (dir != Direction.WEST || i < height - 5) brick(world, x + width, y + i, z + j);
                if (dir != Direction.EAST || i < height - 5) brick(world, x - width, y + i, z + j);
                if (dir != Direction.NORTH || i < height - 5) brick(world, x + j, y + i, z + width);
                if (dir != Direction.SOUTH || i < height - 5) brick(world, x + j, y + i, z - width);
            }
        }

        for (int i = -width + 1; i <= width - 1; i++) {
            for (int j = -width + 1; j <= width - 1; j++) {
                // Floor and ceiling
                brick(world, x + i, y, z + j);
                brick(world, x + i, y + height - 1, z + j);

                for (int k = 1; k <= height - 2; k++) {
                    world.setBlock(
                            new BlockPos(x + i, y + k, z + j),
                            Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_ALL);
                }
            }
        }

        world.destroyBlock(
                new BlockPos(x - dir.getStepX() * 4, y + vOff - 1, z - dir.getStepZ() * 4), false);
        world.destroyBlock(
                new BlockPos(x - dir.getStepX() * 4, y + vOff, z - dir.getStepZ() * 4), false);

        // bait pedestal (1.7.10 pedestal meta 1)
        BlockPos pedestalPos = new BlockPos(x, y + 1, z);
        world.setBlock(pedestalPos, ModBlocks.PEDESTAL.get().defaultBlockState(), Block.UPDATE_ALL);
        if (world.getBlockEntity(pedestalPos) instanceof BlockEntityPedestal pedestal
                && world instanceof ServerLevel server) {
            pedestal.bait = true;
            pedestal.item =
                    ItemPool.getStack(
                            ItemPools.TEMPORARY_GLUNCH_BEYOND_BLACK_ROOM_ITEM_POOL,
                            ItemPool.context(server, world.random));
            pedestal.setChanged();
            BlockState placed = world.getBlockState(pedestalPos);
            world.sendBlockUpdated(pedestalPos, placed, placed, Block.UPDATE_CLIENTS);
        }
    }
}
