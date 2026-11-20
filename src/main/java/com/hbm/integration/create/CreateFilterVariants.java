// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.integration.create;

import com.hbm.registration.ItemStates;
import com.hbm.registration.ItemSubtype;
import com.hbm.registration.Reg;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import net.minecraft.world.item.ItemStack;

/**
 * backport-fix: BF-144 — which NTM variants Create's filters tell apart without "Respect Data".
 *
 * <p>Create's filters compare only the item unless data is respected (FilterItem#testDirect), and
 * a single item put into a funnel's or tunnel's filter slot never respects it. Some NTM items are
 * one item with the variant in a data component, where 1.7.10 had one item per metadata: all
 * bedrock ore products (sort and grade), fluid tanks and canisters (the fluid), scraps (the
 * material), custom machines. A filter for "washed iron bedrock ore" let every bedrock ore
 * through. These variants now count as different items, like different metadata did; what 1.7.10
 * kept in NBT (battery charge, grenades, blueprints, ICF pellets, missiles, ore samples, the multi
 * fluid identifier) still only matters with "Respect Data". Called by CreateFilterVariantMixin.
 */
public final class CreateFilterVariants {

    private static final Set<ItemSubtype> METADATA_LIKE =
            EnumSet.of(
                    ItemSubtype.STATE,
                    ItemSubtype.FLUID_CONTENT,
                    ItemSubtype.SCRAP_MATERIAL,
                    ItemSubtype.CUSTOM_MACHINE);

    private CreateFilterVariants() {}

    /** Both stacks are the same item; false when they are different NTM variants of it. */
    public static boolean sameVariant(ItemStack filter, ItemStack stack) {
        ItemSubtype kind = Reg.itemSubtype(stack.getItem());
        if (kind == null || !METADATA_LIKE.contains(kind)) return true;
        if (ItemSubtype.STATE == kind) return ItemStates.sameState(filter, stack);
        return Objects.equals(kind.getSubtypeData(filter), kind.getSubtypeData(stack));
    }
}
