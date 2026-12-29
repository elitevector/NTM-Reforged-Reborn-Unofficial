// SPDX-FileCopyrightText: 2026 NTM Reforged: Reborn contributors
// SPDX-License-Identifier: GPL-3.0-only

package com.hbm.items.tool;

import com.hbm.backport.InteractionResult;
import com.hbm.backport.TooltipDisplay;
import com.hbm.backport.compat.ItemCompat;
import com.hbm.inventory.ItemStackContainer;
import com.hbm.inventory.container.MenuItemBox;
import com.hbm.inventory.container.ModMenus;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * First Reforged backpack port.
 *
 * This stage implements the reinforced-steel backpack's 54-slot storage and
 * menu. The legacy equipment slot, radiation shielding, upgrades, and special
 * backpack behaviours are intentionally left for separate migration stages.
 */
public final class ItemRebornBackpack extends ItemCompat {

    public static final int CAPACITY = 54;

    public static final MenuItemBox.Layout LAYOUT =
            new MenuItemBox.Layout(
                    6,
                    9,
                    8,
                    18,
                    8,
                    140,
                    198,
                    176,
                    222,
                    6,
                    0x404040,
                    130,
                    ResourceLocation.fromNamespaceAndPath(
                            "minecraft", "textures/gui/container/generic_54.png"));

    public ItemRebornBackpack(Item.Properties properties) {
        super(
                properties
                        .stacksTo(1)
                        .component(DataComponents.CONTAINER, ItemContainerContents.EMPTY));
    }

    @Override
    public InteractionResult backport$use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            player.openMenu(
                    new SimpleMenuProvider(
                            (id, inventory, opener) ->
                                    new MenuItemBox(
                                            ModMenus.BACKPACK.get(),
                                            id,
                                            inventory,
                                            LAYOUT,
                                            new ItemStackContainer(opener, stack, CAPACITY)),
                            stack.getHoverName()));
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
        adder.accept(
                Component.translatable("tooltip.hbm.backpack.storage_capacity", CAPACITY));
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }
}
