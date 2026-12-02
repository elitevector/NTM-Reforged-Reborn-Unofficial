// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blockentity.network;

import com.hbm.blockentity.GraphResident;
import com.hbm.blocks.ModBlockEntities;
import com.hbm.blocks.network.FluidPumpBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import com.hbm.backport.storage.ValueInput;
import com.hbm.backport.storage.ValueOutput;
import org.jspecify.annotations.Nullable;
import com.hbm.backport.BlockEntityCompat;

/**
 * Block entity of the deprecated single-block pump ({@link FluidPumpBlock}). 1.7.10 master keeps
 * TileEntityFluidPump but only as a pipe; here it only remembers the fluid type the pump had, to
 * type the pump's pipe node when an old world loads.
 */
public class BlockEntityFluidPump extends BlockEntityCompat implements GraphResident {

    public @Nullable Fluid type;

    public BlockEntityFluidPump(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PIPE_PUMP.get(), pos, state);
    }

    @Override
    public void onGraphLoad(ServerLevel server) {
        if (getBlockState().getBlock() instanceof FluidPumpBlock pump)
            pump.restoreNode(server, worldPosition, getBlockState(), type);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        String id = input.getStringOr("type", "");
        Fluid decoded = id.isEmpty() ? null : BuiltInRegistries.FLUID.get(ResourceLocation.parse(id));
        type = decoded == null || decoded == Fluids.EMPTY ? null : decoded;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (type != null) output.putString("type", BuiltInRegistries.FLUID.getKey(type).toString());
    }
}
