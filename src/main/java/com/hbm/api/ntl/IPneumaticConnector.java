// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.api.ntl;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public interface IPneumaticConnector {
    default boolean canConnectPneumatic(Direction dir) {
        return true;
    }

    /** {@code side} is the connector's own face; the block state lets a block decide by facing. */
    default boolean canConnectPneumatic(BlockState state, Direction side) {
        return canConnectPneumatic(side);
    }
}
