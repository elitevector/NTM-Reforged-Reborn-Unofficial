// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blocks.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import com.hbm.backport.compat.BlockItemCompat;
import com.hbm.backport.compat.BlockCompat;

public class BlockHadronCoil extends BlockCompat {

    public static final MapCodec<BlockHadronCoil> CODEC = simpleCodec(BlockHadronCoil::new);

    public BlockHadronCoil(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    // Upstream a8009c86d: the legacy "coil strength" tooltip is gone, plain block item now.
    public static class CoilItem extends BlockItemCompat {

        public CoilItem(Block block, Properties props) {
            super(block, props);
        }
    }
}
