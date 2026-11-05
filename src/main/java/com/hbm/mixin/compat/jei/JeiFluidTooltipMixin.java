// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.mixin.compat.jei;

import com.hbm.inventory.fluid.trait.FluidTraitTooltip;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/**
 * backport-fix: BF-031 NTM fluids are NeoForge fluids in ntm-next, so JEI shows them as its own
 * fluid ingredients (the square icons, in the list and in recipes) and only prints the name. In
 * 1.7.10 NEI showed fluid icon items whose tooltip listed the fluid's traits (temperature,
 * flammable, corrosive, ...). This appends the same lines (FluidTraitTooltip, as on
 * ItemFluidIcon and the machine GUIs) to every JEI fluid tooltip; non-NTM fluids get nothing.
 *
 * <p>JEI's NeoForge FluidHelper is internal: targeted by name and require = 0, so a JEI version
 * with another signature just skips it instead of failing to start.
 *
 * <p>backport-fix: BF-138 wraps the whole method instead of injecting at its TAIL. JEI 19.70's
 * build reuses local slot 0 ({@code this}) for the fluid's registry key inside getTooltip, so at
 * the TAIL slot 0 is no longer {@code this} and the injected handler call failed verification
 * (VerifyError "Bad type on operand stack", JEI and the game did not start). A method wrapper
 * calls the untouched original first and adds the lines after it, whatever its locals are.
 */
@Pseudo
@Mixin(targets = "mezz.jei.neoforge.platform.FluidHelper", remap = false)
public abstract class JeiFluidTooltipMixin {

    @WrapMethod(
            method =
                    "getTooltip(Ljava/util/List;Lnet/neoforged/neoforge/fluids/FluidStack;"
                            + "Lnet/minecraft/world/item/TooltipFlag;)V",
            require = 0)
    private void hbm$fluidTraits(
            List<Component> tooltip,
            FluidStack ingredient,
            TooltipFlag flag,
            Operation<Void> original) {
        original.call(tooltip, ingredient, flag);
        if (tooltip == null || ingredient.isEmpty()) return;
        FluidTraitTooltip.addInfo(ingredient.getFluid(), tooltip::add);
    }
}
