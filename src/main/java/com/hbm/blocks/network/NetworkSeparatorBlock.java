// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blocks.network;

import com.hbm.blockentity.network.BlockEntityNetworkSeparator;
import com.hbm.blocks.ITickingBlock;
import com.hbm.blocks.ModBlockEntities;
import com.hbm.blocks.multiblock.BlockMultiblockCore;
import com.hbm.capability.ICapabilityBlock;
import com.hbm.capability.MachineCaps;
import com.hbm.interfaces.ILookOverlay;
import com.hbm.util.BobMathUtil;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import com.hbm.backport.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * 1.7.10 master BlockNetworkSeparator (replaces the deprecated {@link CableDiodeBlock}): 1x2x3,
 * power ports on the two bottom end cells only (layout hbm:network_separator).
 */
public class NetworkSeparatorBlock extends BlockMultiblockCore
        implements ITickingBlock, ILookOverlay, ICapabilityBlock {

    public static Consumer<BlockEntityNetworkSeparator> OPEN_SCREEN = separator -> {};

    public NetworkSeparatorBlock(Properties props) {
        super(props);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlockEntityNetworkSeparator(pos, state);
    }

    @Override
    protected InteractionResult useAtCore(
            BlockState coreState, Level level, BlockPos core, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        if (!(level.getBlockEntity(core) instanceof BlockEntityNetworkSeparator separator))
            return InteractionResult.PASS;
        if (level.isClientSide()) OPEN_SCREEN.accept(separator);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void buildLookOverlay(Level level, BlockPos pos, ILookOverlay.LookInfo info) {
        if (!(level.getBlockEntity(pos) instanceof BlockEntityNetworkSeparator separator)) return;
        info.title(getName().getString(), 0xffff00, 0x404000)
                .line(
                        ChatFormatting.GREEN
                                + "-> "
                                + ChatFormatting.RESET
                                + BobMathUtil.getShortNumber(separator.deltaTick())
                                + "HE/t"
                                + ChatFormatting.RED
                                + " ->")
                .line(
                        ChatFormatting.GREEN
                                + "-> "
                                + ChatFormatting.RESET
                                + BobMathUtil.getShortNumber(separator.deltaSecond())
                                + "HE/s"
                                + ChatFormatting.RED
                                + " ->")
                .line("Configured: " + BobMathUtil.getShortNumber(separator.configuredLimit) + "HE/t")
                .line("Priority: " + ChatFormatting.YELLOW + separator.priority.name());
        if (separator.redstone) info.line(ChatFormatting.RED + "Disabled by redstone");
    }

    @Override
    public MachineCaps caps() {
        return MachineCaps.of(ModBlockEntities.NETWORK_SEPARATOR).powerIn().powerOut();
    }
}
