// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.mixin.compat;

import com.hbm.integration.create.CreateFilterVariants;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * backport-fix: BF-144 — Create's item check behind every filter (list filters, the filter slot
 * of funnels, tunnels, arms and the like): without "Respect Data" two stacks of one NTM item that
 * are different variants (CreateFilterVariants) no longer match.
 */
@Mixin(targets = "com.simibubi.create.content.logistics.filter.FilterItem", remap = false)
public abstract class CreateFilterVariantMixin {

    @Inject(method = "testDirect", at = @At("RETURN"), cancellable = true)
    private static void hbm$tellVariantsApart(
            ItemStack filter, ItemStack stack, boolean matchNBT, CallbackInfoReturnable<Boolean> cir) {
        if (matchNBT || !cir.getReturnValueZ() || stack.getItem() != filter.getItem()) return;
        if (!CreateFilterVariants.sameVariant(filter, stack)) cir.setReturnValue(Boolean.FALSE);
    }
}
