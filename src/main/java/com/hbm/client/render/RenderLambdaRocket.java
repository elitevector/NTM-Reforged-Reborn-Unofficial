// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.client.render;

import com.hbm.backport.client.core.CameraRenderState;
import com.hbm.backport.client.core.EntityRenderState;
import com.hbm.backport.client.core.EntityRenderer;
import com.hbm.backport.client.core.SubmitNodeCollector;
import com.hbm.backport.client.rendertype.RenderTypes;
import com.hbm.entity.missile.EntityRocketLambda;
import com.hbm.items.weapon.sedna.factory.LegoClient;
import com.hbm.lib.crankshaft.ConcurrentRenderStateExtraction;
import com.hbm.main.ResourceManager;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.phys.Vec3;

public class RenderLambdaRocket extends EntityRenderer<EntityRocketLambda, RenderLambdaRocket.State>
        implements ConcurrentRenderStateExtraction {

    private static final RenderType ROCKET =
            RenderTypes.entityCutoutCull(ResourceManager.lambda_rocket_tex);

    public RenderLambdaRocket(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0F;
    }

    @Override
    protected boolean affectedByCulling(EntityRocketLambda entity) {
        return false;
    }

    @Override
    public boolean shouldRender(
            EntityRocketLambda entity, Frustum culler, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(EntityRocketLambda entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.ticks = entity.tickCount + partialTicks;
    }

    @Override
    public void submit(
            State state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera) {
        int light = state.lightCoords;
        collector.submitCustomGeometry(
                poseStack,
                ROCKET,
                (pose, buffer) -> ResourceManager.lambda_rocket.render(pose, buffer, light, -1));

        // move the flare one block towards the player so it doesn't clip into the model
        Vec3 toRocket = new Vec3(state.x, state.y, state.z).subtract(camera.pos);
        if (toRocket.lengthSqr() > 1.0E-6D) {
            Vec3 vec = toRocket.normalize().scale(-1D);
            poseStack.pushPose();
            poseStack.translate(vec.x, vec.y, vec.z);
            poseStack.scale(2F, 2F, 2F);
            LegoClient.renderFlare(
                    poseStack, collector, camera.orientation, state.ticks, 1F, 0.75F, 0.5F);
            poseStack.popPose();
        }

        super.submit(state, poseStack, collector, camera);
    }

    public static final class State extends EntityRenderState {
        float ticks;
    }
}
