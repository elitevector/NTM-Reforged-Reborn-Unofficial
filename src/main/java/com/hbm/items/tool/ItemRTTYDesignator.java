// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.items.tool;

import com.hbm.api.redstoneoverradio.IRORInteractive;
import com.hbm.backport.Nbt;
import com.hbm.blockentity.network.RTTYSystem;
import com.hbm.items.IItemControlReceiver;
import com.hbm.items.ModDataComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import com.hbm.backport.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import com.hbm.backport.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import com.hbm.backport.compat.ItemCompat;

/** Redstone-over-radio designator: broadcasts the aimed-at position as "x:y:z" on its channel. */
public class ItemRTTYDesignator extends ItemCompat implements IItemControlReceiver {

    public static final String KEY_CHANNEL = ItemRTTYPager.KEY_CHANNEL;

    public static Consumer<Player> OPEN_SCREEN = player -> {};

    public ItemRTTYDesignator(Properties properties) {
        super(properties);
    }

    // shares the "chan" component with the pager, the 1.7.10 original uses the same NBT key for both
    public static String channel(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.RTTY_PAGER_CHANNEL.get(), "");
    }

    @Override
    public InteractionResult backport$use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);

        if (player.isShiftKeyDown() && level.isClientSide()) {
            OPEN_SCREEN.accept(player);
        } else if (!level.isClientSide() && !player.isShiftKeyDown()) {
            if (!stack.has(ModDataComponents.RTTY_PAGER_CHANNEL.get()))
                return InteractionResult.SUCCESS;
            // a miss still yields the last block along the ray, like the original's rayTrace with
            // returnLastUncollidableBlock
            HitResult hit = player.pick(300.0D, 1.0F, false);
            if (!(hit instanceof BlockHitResult bhr)) return InteractionResult.SUCCESS;

            BlockPos pos = bhr.getBlockPos().relative(bhr.getDirection());
            String coords =
                    pos.getX()
                            + IRORInteractive.PARAM_SEPARATOR
                            + pos.getY()
                            + IRORInteractive.PARAM_SEPARATOR
                            + pos.getZ();

            RTTYSystem.broadcast(level, channel(stack), coords);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag flag) {
        if (!stack.has(ModDataComponents.RTTY_PAGER_CHANNEL.get()) || channel(stack).isEmpty()) {
            adder.accept(
                    Component.translatable("desc.item.rttyPager.noChannelSet")
                            .withStyle(ChatFormatting.RED));
        } else {
            adder.accept(
                    Component.translatable("desc.item.rttyPager.channel", channel(stack))
                            .withStyle(ChatFormatting.YELLOW));
        }
    }

    @Override
    public void receiveControl(ServerPlayer player, ItemStack stack, CompoundTag data) {
        String channel = Nbt.getStringOr(data, KEY_CHANNEL, "");
        if (channel.length() > ItemRTTYPager.MAX_CHANNEL_LENGTH)
            channel = channel.substring(0, ItemRTTYPager.MAX_CHANNEL_LENGTH);
        stack.set(ModDataComponents.RTTY_PAGER_CHANNEL.get(), channel);
    }
}
