// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.mixin.compat;

import com.hbm.backport.client.itemmodel.ItemDefinitionRenderer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.resources.model.BakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * backport-fix: BF-145 — as CreateFlatItemMixin, for Create's static item helpers: the filter
 * slot of funnels, tunnels and other value boxes, and items on depots.
 */
@Mixin(
        targets = {
            "com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxRenderer",
            "com.simibubi.create.content.logistics.depot.DepotRenderer"
        },
        remap = false)
public abstract class CreateFlatItemStaticMixin {

    @WrapOperation(
            method = {"renderItemIntoValueBox", "renderItem"},
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/resources/model/BakedModel;isGui3d()Z"),
            require = 0x0)
    private static boolean hbm$flatIsFlatToo(BakedModel model, Operation<Boolean> original) {
        if (!(model instanceof ItemDefinitionRenderer.Model)) return original.call(model);
        return model.usesBlockLight();
    }
}
