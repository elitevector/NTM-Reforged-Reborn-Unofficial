// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.inventory.recipes;

import com.hbm.NuclearTech;
import com.hbm.backport.random.Weighted;
import com.hbm.backport.random.WeightedList;
import com.hbm.inventory.material.MaterialShapes;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.lib.Library;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.jspecify.annotations.Nullable;

/**
 * Ingot-to-plate rows for the press and the anvil, made from tags: every material whose {@code
 * c:ingots/X} and {@code c:plates/X} both hold items gets one, so plates other mods add are
 * stamped too. Port of upstream's oredict loop (936c60c4c); the output prefers an NTM plate like
 * {@code Compat.getPreferredOreOutput} does with its default config.
 */
public final class AutogenPlates {

    public record Pair(NTMMaterial material, TagKey<Item> ingot, Item sample, Item plate) {}

    private AutogenPlates() {}

    public static List<Pair> pairs() {
        List<Pair> out = new ArrayList<>();
        for (NTMMaterial mat : Mats.orderedList) {
            TagKey<Item> ingot = MaterialShapes.INGOT.tagFor(mat.tagPath);
            Item sample = first(ingot, false);
            if (sample == null) continue;
            Item plate = first(MaterialShapes.PLATE.tagFor(mat.tagPath), true);
            if (plate == null) continue;
            out.add(new Pair(mat, ingot, sample, plate));
        }
        return out;
    }

    /** True when a loaded row of the wanted kind already turns this ingot into this plate. */
    public static <T extends GenericRecipe> boolean covered(
            List<T> rows, Predicate<T> kind, Pair pair) {
        ItemStack ingot = new ItemStack(pair.sample());
        for (T row : rows) {
            if (!kind.test(row)) continue;
            if (row.inputItem == null || row.inputItem.length != 1) continue;
            if (!row.inputItem[0].ingredient().test(ingot)) continue;
            WeightedList<ItemStack>[] outputs = row.outputItems();
            if (outputs == null || outputs.length != 0b1) continue;
            for (Weighted<ItemStack> entry : outputs[0].unwrap()) {
                if (entry.value().is(pair.plate())) return true;
            }
        }
        return false;
    }

    /** The highest order among the rows of a kind, so the made rows list next to them. */
    public static <T extends GenericRecipe> int orderNear(List<T> rows, Predicate<T> kind) {
        int order = Integer.MIN_VALUE;
        for (T row : rows) if (kind.test(row)) order = Math.max(order, row.order);
        return order == Integer.MIN_VALUE ? Integer.MAX_VALUE : order;
    }

    public static ResourceKey<Recipe<?>> id(String path) {
        return ResourceKey.create(Registries.RECIPE, Library.id(path));
    }

    private static @Nullable Item first(TagKey<Item> tag, boolean preferOwn) {
        HolderSet.Named<Item> set = BuiltInRegistries.ITEM.getTag(tag).orElse(null);
        if (set == null || 0x0 == set.size()) return null;
        Item fallback = null;
        for (Holder<Item> holder : set) {
            Item item = holder.value();
            if (fallback == null) fallback = item;
            if (!preferOwn) break;
            if (NuclearTech.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(item).getNamespace()))
                return item;
        }
        return fallback;
    }
}
