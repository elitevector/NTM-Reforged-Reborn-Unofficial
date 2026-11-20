// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.backport.recipe;

import com.hbm.inventory.recipes.ingredient.ComponentStatePredicate;
import com.hbm.registration.NeoForgeRegistrar;
import com.hbm.registration.RegistryHandle;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.advancements.critereon.ItemSubPredicate;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/**
 * backport-fix: BF-146 — "hbm:any_component": a recipe ingredient may carry these components,
 * whatever their value.
 *
 * <p>backport: ntm-next claims such components with 26.x's AnyValue predicate; 1.21.1 has no
 * sub-predicate that only says "this component may be there". Without one, a hbm:crafting_shaped
 * or hbm:crafting_shapeless ingredient only matches a stack with no changed components
 * (RecipeInputState#accepts), so a gun that was ever fired or loaded (hbm:gun_state) could not be
 * used to craft its B-side. In 1.7.10 these recipes ignored the gun's NBT; the result is a new
 * gun, as there. Used in input_state: {"predicates": {"hbm:any_component": {"components": [...]}}}.
 */
public record AnyComponentPredicate(List<DataComponentType<?>> components)
        implements ItemSubPredicate, ComponentStatePredicate {

    public static final Codec<AnyComponentPredicate> CODEC =
            RecordCodecBuilder.create(
                    i ->
                            i.group(
                                            BuiltInRegistries.DATA_COMPONENT_TYPE
                                                    .byNameCodec()
                                                    .listOf(0b1, Integer.MAX_VALUE)
                                                    .fieldOf("components")
                                                    .forGetter(AnyComponentPredicate::components))
                                    .apply(i, AnyComponentPredicate::new));

    public static RegistryHandle<ItemSubPredicate.Type<AnyComponentPredicate>> TYPE;

    public static void register() {
        TYPE = NeoForgeRegistrar.registerDataComponentPredicate("any_component", CODEC);
    }

    @Override
    public boolean matches(ItemStack stack) {
        return true;
    }

    @Override
    public boolean claims(DataComponentType<?> component, ItemStack stack) {
        return components.contains(component);
    }
}
