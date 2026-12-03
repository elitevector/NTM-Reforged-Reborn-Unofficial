// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blocks;

import static com.hbm.blocks.MachineBlockTags.EnumBlockTag.*;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

// 1.7.10 com.hbm.blocks.BlockTags, renamed so it does not clash with vanilla's BlockTags
public class MachineBlockTags {

    private static Map<Item, EnumBlockTag[]> tagMap;

    // backport: registry objects only exist after registration, so the map is built on first use
    private static void init() {
        tagMap = new HashMap<>();
        registerTags(ModBlocks.HEATER_FIREBOX, HEAT_SOURCE, POLLUTING, EXHAUST_COMPATIBLE);
        registerTags(ModBlocks.HEATER_OILBURNER, HEAT_SOURCE, POLLUTING, EXHAUST_COMPATIBLE);
        registerTags(ModBlocks.HEATER_ELECTRIC, HEAT_SOURCE);
        registerTags(ModBlocks.HEATER_HEATEX, HEAT_SOURCE);
    }

    public static void registerTags(ItemLike machine, EnumBlockTag... tags) {
        tagMap.put(machine.asItem(), tags);
    }

    public static enum EnumBlockTag {
        HEAT_SOURCE(ChatFormatting.RED),
        POLLUTING(ChatFormatting.GRAY),
        EXHAUST_COMPATIBLE(ChatFormatting.GRAY);

        public final ChatFormatting color;
        public final String unlocalizedName;

        private EnumBlockTag(ChatFormatting color) {
            this.color = color;
            this.unlocalizedName = "blocktag." + this.name().toLowerCase(Locale.US);
        }

        public String getUnlocalizedName() {
            return unlocalizedName;
        }
    }

    public static EnumBlockTag[] getTags(ItemStack stack) {
        if (tagMap == null) init();
        return tagMap.get(stack.getItem());
    }

    // client tooltip, registered at EventPriority.LOW like upstream
    public static void drawTooltip(ItemStack stack, List<Component> tooltip) {
        EnumBlockTag[] tags = getTags(stack);
        if (tags != null) {
            for (EnumBlockTag tag : tags) {
                tooltip.add(Component.translatable(tag.getUnlocalizedName()).withStyle(tag.color));
            }
        }
    }
}
