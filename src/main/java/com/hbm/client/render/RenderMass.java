// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.client.render;

import com.hbm.backport.client.core.CameraRenderState;
import com.hbm.backport.client.core.EntityRenderState;
import com.hbm.backport.client.core.EntityRenderer;
import com.hbm.backport.client.core.SubmitNodeCollector;
import com.hbm.backport.client.rendertype.RenderTypes;
import com.hbm.entity.mob.EntityMass;
import com.hbm.entity.mob.EntityMass.MassFragment;
import com.hbm.entity.mob.EntityMass.MassFragmentType;
import com.hbm.lib.crankshaft.ConcurrentRenderStateExtraction;
import com.hbm.main.ResourceManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class RenderMass extends EntityRenderer<EntityMass, RenderMass.State>
        implements ConcurrentRenderStateExtraction {

    // 1.7.10 disables culling for the fragments
    private static final RenderType TYPE = RenderTypes.entityCutoutNoCull(ResourceManager.mass_tex);
    private static final int[] PARTS = new int[MassFragmentType.values().length];

    static {
        for (MassFragmentType type : MassFragmentType.values())
            PARTS[type.ordinal()] = ResourceManager.mass.partId(type.model);
    }

    public RenderMass(EntityRendererProvider.Context context) {
        super(context);
        this.shadowStrength = 0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(EntityMass entity, State state, float interp) {
        super.extractRenderState(entity, state, interp);

        int count = entity.frags.size();
        if (state.frags == null || state.frags.length != count * 7)
            state.frags = new double[count * 7];

        for (int i = 0; i < count; i++) {
            MassFragment frag = entity.frags.get(i);
            int o = i * 7;
            state.frags[o] = frag.prevX + (frag.posX - frag.prevX) * interp;
            state.frags[o + 1] = frag.prevY + (frag.posY - frag.prevY) * interp;
            state.frags[o + 2] = frag.prevZ + (frag.posZ - frag.prevZ) * interp;
            state.frags[o + 3] = frag.prevYaw + (frag.yaw - frag.prevYaw) * interp;
            state.frags[o + 4] = frag.prevPitch + (frag.pitch - frag.prevPitch) * interp;
            state.frags[o + 5] = frag.prevRoll + (frag.roll - frag.prevRoll) * interp;
            state.frags[o + 6] = PARTS[frag.type.ordinal()];
        }
    }

    @Override
    public void submit(
            State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {

        int light = state.lightCoords;
        float scale = 0.75F;

        poseStack.pushPose();
        poseStack.translate(0F, 1.5F, 0F);

        if (state.frags != null) {
            for (int o = 0; o < state.frags.length; o += 7) {
                poseStack.pushPose();
                poseStack.translate(state.frags[o], state.frags[o + 1], state.frags[o + 2]);
                poseStack.mulPose(Axis.ZP.rotationDegrees((float) state.frags[o + 4]));
                poseStack.mulPose(Axis.YP.rotationDegrees((float) state.frags[o + 3]));
                poseStack.mulPose(Axis.XP.rotationDegrees((float) state.frags[o + 5]));
                poseStack.scale(scale, scale, scale);
                int part = (int) state.frags[o + 6];
                if (part >= 0)
                    collector.submitCustomGeometry(
                            poseStack,
                            TYPE,
                            (pose, buffer) ->
                                    ResourceManager.mass.renderPart(pose, buffer, light, -1, part));
                poseStack.popPose();
            }
        }

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    public static final class State extends EntityRenderState {
        /** x, y, z, yaw, pitch, roll, part id per fragment */
        double[] frags;
    }
}
