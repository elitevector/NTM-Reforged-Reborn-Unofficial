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
 * backport-fix: BF-145 — Create draws an item lying flat or standing up as a block by asking its
 * model isGui3d(): flat items are drawn at half size and pulled out of filter slots, laid down on
 * belts and depots. NTM items drawn by the 26.x item models (ItemDefinitionRenderer.Model:
 * bedrock ores, bobbleheads, HIMARS rockets...) always answer "block", so in Create they sank into
 * funnel and tunnel filters and stood upright on belts. In Create's item renderers our model
 * answers what it is: a model lit like a flat item is flat. Nothing changes outside Create.
 */
@Mixin(
        targets = {
            "com.simibubi.create.foundation.blockEntity.behaviour.ValueBox$ItemValueBox",
            "com.simibubi.create.content.kinetics.belt.BeltRenderer",
            "com.simibubi.create.content.kinetics.mechanicalArm.ArmRenderer",
            "com.simibubi.create.content.kinetics.mechanicalArm.ArmVisual",
            "com.simibubi.create.content.kinetics.deployer.DeployerRenderer",
            "com.simibubi.create.content.kinetics.saw.SawRenderer",
            "com.simibubi.create.content.fluids.drain.ItemDrainRenderer",
            "com.simibubi.create.content.decoration.placard.PlacardRenderer",
            "com.simibubi.create.content.logistics.tableCloth.TableClothRenderer"
        },
        remap = false)
public abstract class CreateFlatItemMixin {

    @WrapOperation(
            method = {"renderContents", "renderItem", "renderSafe", "updateAngles", "renderItems"},
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/resources/model/BakedModel;isGui3d()Z"),
            require = 0)
    private boolean hbm$flatIsFlat(BakedModel model, Operation<Boolean> original) {
        return model instanceof ItemDefinitionRenderer.Model
                ? model.usesBlockLight()
                : original.call(model);
    }
}
