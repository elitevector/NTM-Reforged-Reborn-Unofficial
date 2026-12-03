// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.items.block;

import com.hbm.items.PersistentInfoBlockItem;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import com.hbm.backport.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/**
 * Item for the multiblock fluid tanks (1.7.10 MachineOrbus / MachineFluidTank / MachineBigAssTank
 * addInformation): capacity and compatibility lines first, the stored contents (persistent info) after.
 * Lines come from desc.hbm.&lt;block&gt;.capacity and desc.hbm.&lt;block&gt;.line1..N, like the barrels.
 */
public class ItemBlockFluidTank extends PersistentInfoBlockItem {

    private final int capacity;
    private final int descLines;

    public ItemBlockFluidTank(Block block, Properties props, int capacity, int descLines) {
        super(block, props);
        this.capacity = capacity;
        this.descLines = descLines;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag flag) {
        {
            String key = "desc.hbm." + BuiltInRegistries.BLOCK.getKey(getBlock()).getPath();
            adder.accept(
                    Component.translatable(
                            key + ".capacity", String.format(Locale.US, "%,d", capacity)));
            for (int i = 0x1; descLines >= i; ++i) {
                adder.accept(Component.translatable(key + ".line" + i));
            }
        }
        super.appendHoverText(stack, context, display, adder, flag);
    }
}
