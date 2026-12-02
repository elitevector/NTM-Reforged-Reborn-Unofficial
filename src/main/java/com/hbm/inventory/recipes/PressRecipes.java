// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.inventory.recipes;

import com.hbm.inventory.recipes.ingredient.CountIngredient;
import com.hbm.inventory.recipes.loader.SimpleGenericRecipes;
import com.hbm.items.machine.ItemStamp.StampType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public class PressRecipes extends SimpleGenericRecipes<PressRecipe> {

    public static final PressRecipes INSTANCE = new PressRecipes();

    @Override
    protected String registryName() {
        return "press";
    }

    @Override
    protected RecipeSerializer<PressRecipe> serializer() {
        return PressRecipe.SERIALIZER;
    }

    // upstream 936c60c4c: the plate stamp takes every ingot whose plate exists (autogen over tags)
    @Override
    protected void synthesize(List<PressRecipe> found) {
        String plate = StampTypes.name(StampType.PLATE);
        int order = AutogenPlates.orderNear(found, r -> plate.equals(r.stampType));
        for (AutogenPlates.Pair pair : AutogenPlates.pairs()) {
            if (AutogenPlates.covered(found, r -> plate.equals(r.stampType), pair)) continue;
            String name = "press.autogen_plate_" + pair.material().tagPath;
            PressRecipe recipe = new PressRecipe(name).setStampType(StampType.PLATE);
            recipe.inputItems(CountIngredient.of(pair.ingot(), 1))
                    .outputItems(new ItemStack(pair.plate()));
            recipe.order = order;
            recipe.bind(AutogenPlates.id("press/" + name));
            found.add(recipe);
        }
    }

    public ItemStack getOutput(ItemStack input, @Nullable StampType stampType) {
        PressRecipe recipe = getRecipe(input, stampType);
        return recipe == null ? ItemStack.EMPTY : recipe.output().copy();
    }

    public @Nullable PressRecipe getRecipe(ItemStack input, @Nullable StampType stampType) {
        if (input.isEmpty() || stampType == null) return null;
        String name = StampTypes.name(stampType);
        return findByItem(
                input, r -> name.equals(r.stampType) && r.inputItem[0].matchesItem(input));
    }

    // backport-fix: BF-128 (GitHub #47) by the item in the stamp slot, with every type it has
    public ItemStack getOutput(ItemStack input, ItemStack stamp) {
        PressRecipe recipe = getRecipe(input, stamp);
        return recipe == null ? ItemStack.EMPTY : recipe.output().copy();
    }

    public @Nullable PressRecipe getRecipe(ItemStack input, ItemStack stamp) {
        if (input.isEmpty()) return null;
        Set<String> types = StampTypes.typesOf(stamp);
        if (types.isEmpty()) return null;
        return findByItem(
                input, r -> types.contains(r.stampType) && r.inputItem[0].matchesItem(input));
    }
}
