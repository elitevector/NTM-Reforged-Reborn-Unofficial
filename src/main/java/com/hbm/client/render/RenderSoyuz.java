// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.client.render;

import com.hbm.entity.missile.EntitySoyuz;
import com.hbm.items.weapon.sedna.factory.LegoClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.hbm.lib.crankshaft.ConcurrentRenderStateExtraction;
import com.hbm.backport.client.core.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import com.hbm.backport.client.core.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import com.hbm.backport.client.core.EntityRenderState;
import com.hbm.backport.client.core.CameraRenderState;
import net.minecraft.world.phys.Vec3;

public class RenderSoyuz extends EntityRenderer<EntitySoyuz, RenderSoyuz.State>
        implements ConcurrentRenderStateExtraction {

    public RenderSoyuz(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0F;
    }

    @Override
    protected boolean affectedByCulling(EntitySoyuz entity) {
        return false;
    }

    @Override
    public boolean shouldRender(
            EntitySoyuz entity, Frustum culler, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(EntitySoyuz entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.skin = SoyuzMesh.wrapSkin(entity.getSkin());
        state.ticks = entity.tickCount + partialTicks;
    }

    @Override
    public void submit(
            State state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera) {
        SoyuzMesh.submit(poseStack, collector, state.lightCoords, state.skin);

        // engine flares, moved 1.5 blocks towards the player so they don't clip into the model
        // (only on this renderer: the Flywheel visual of the Soyuz has no flares)
        Vec3 toRocket = new Vec3(state.x, state.y, state.z).subtract(camera.pos);
        if (toRocket.lengthSqr() > 1.0E-6D) {
            Vec3 vec = toRocket.normalize().scale(-1.5D);
            poseStack.pushPose();
            poseStack.translate(vec.x, vec.y, vec.z);
            flare(state, poseStack, collector, camera, 0D, 0D);
            flare(state, poseStack, collector, camera, 2.5D, 0D);
            flare(state, poseStack, collector, camera, -2.5D, 0D);
            flare(state, poseStack, collector, camera, 0D, 2.5D);
            flare(state, poseStack, collector, camera, 0D, -2.5D);
            poseStack.popPose();
        }

        super.submit(state, poseStack, collector, camera);
    }

    private static void flare(
            State state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera,
            double x,
            double z) {
        poseStack.pushPose();
        poseStack.translate(x, 0D, z);
        poseStack.scale(1.5F, 1.5F, 1.5F);
        LegoClient.renderFlare(
                poseStack, collector, camera.orientation, state.ticks, 1F, 0.75F, 0.5F);
        poseStack.popPose();
    }

    public static final class State extends EntityRenderState {
        int skin;
        float ticks;
    }
}
