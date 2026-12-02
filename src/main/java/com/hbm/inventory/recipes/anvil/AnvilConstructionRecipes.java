// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.inventory.recipes.anvil;

import com.hbm.config.BalanceConfig;
import com.hbm.inventory.recipes.AutogenPlates;
import com.hbm.inventory.recipes.anvil.AnvilConstructionRecipe.OverlayType;
import com.hbm.inventory.recipes.ingredient.CountIngredient;
import com.hbm.inventory.recipes.loader.SimpleGenericRecipes;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;

public class AnvilConstructionRecipes extends SimpleGenericRecipes<AnvilConstructionRecipe> {

    public static final AnvilConstructionRecipes INSTANCE = new AnvilConstructionRecipes();

    // upstream 936c60c4c: tier 3 ingot-to-plate smithing for every ingot whose plate exists
    @Override
    protected void synthesize(List<AnvilConstructionRecipe> found) {
        int order = AutogenPlates.orderNear(found, r -> r.getOverlay() == OverlayType.SMITHING);
        boolean unlock = BalanceConfig.enableLBSM && BalanceConfig.enableLBSMUnlockAnvil;
        for (AutogenPlates.Pair pair : AutogenPlates.pairs()) {
            if (AutogenPlates.covered(found, r -> true, pair)) continue;
            String name = "anvil.autogen_plate_" + pair.material().tagPath;
            AnvilConstructionRecipe recipe =
                    new AnvilConstructionRecipe(name)
                            .setTier(AnvilConstructionRecipe.unlockedTier(3, unlock))
                            .setOverlay(OverlayType.SMITHING);
            recipe.inputItems(CountIngredient.of(pair.ingot(), 1))
                    .outputItems(new ItemStack(pair.plate()));
            recipe.order = order;
            recipe.bind(AutogenPlates.id("anvil_construction/" + name));
            found.add(recipe);
        }
    }

    @Override
    protected String registryName() {
        return "anvil_construction";
    }

    @Override
    protected RecipeSerializer<AnvilConstructionRecipe> serializer() {
        return AnvilConstructionRecipe.SERIALIZER;
    }
}
