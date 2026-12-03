// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.client.render;

import com.hbm.backport.client.core.BlockEntityRenderState;
import com.hbm.backport.client.core.BlockEntityRenderer;
import com.hbm.backport.client.core.CameraRenderState;
import com.hbm.backport.client.core.ModelFeatureRenderer;
import com.hbm.backport.client.core.SubmitNodeCollector;
import com.hbm.backport.client.rendertype.RenderTypes;
import com.hbm.blockentity.machine.BlockEntityMachineTrackingRadar;
import com.hbm.lib.crankshaft.ConcurrentRenderStateExtraction;
import com.hbm.main.ResourceManager;
import com.hbm.render.loader.HFRWavefrontObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The "Base" part is baked into the block model (models/block/machine_tracking_radar.json). */
public final class RenderTrackingRadar
        implements BlockEntityRenderer<BlockEntityMachineTrackingRadar, RenderTrackingRadar.State>,
                ConcurrentRenderStateExtraction {

    private static final HFRWavefrontObject MODEL = ResourceManager.tracking_radar;
    private static final int MOUNT = MODEL.partId("Mount");
    private static final int DISH = MODEL.partId("Dish");
    private static final RenderType TYPE =
            RenderTypes.entityCutoutCull(ResourceManager.tracking_radar_tex);

    @Override
    public AABB getRenderBoundingBox(BlockEntityMachineTrackingRadar be) {
        BlockPos pos = be.getBlockPos();
        return new AABB(
                pos.getX() - 5,
                pos.getY(),
                pos.getZ() - 5,
                pos.getX() + 6,
                pos.getY() + 16,
                pos.getZ() + 6);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public void extractRenderState(
            BlockEntityMachineTrackingRadar be,
            State state,
            float partialTicks,
            Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(
                be, state, partialTicks, cameraPosition, breaking);
        state.rot = be.prevRot + (be.rot - be.prevRot) * partialTicks;
        state.lift = be.prevLift + (be.lift - be.prevLift) * partialTicks;
    }

    @Override
    public void submit(
            State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(90));
        pose.mulPose(Axis.YP.rotationDegrees(state.rot));
        collector.submitCustomGeometry(
                pose,
                TYPE,
                (p, buffer) -> MODEL.renderPart(p, buffer, state.lightCoords, -1, MOUNT));
        pose.translate(0, 9.375, 0);
        pose.mulPose(Axis.XP.rotationDegrees(state.lift + 90));
        pose.translate(0, -9.375, 0);
        collector.submitCustomGeometry(
                pose,
                TYPE,
                (p, buffer) -> MODEL.renderPart(p, buffer, state.lightCoords, -1, DISH));
        pose.popPose();
    }

    public static final class State extends BlockEntityRenderState {
        public float rot;
        public float lift;
    }
}
