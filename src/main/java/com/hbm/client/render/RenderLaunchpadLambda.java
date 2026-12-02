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
import com.hbm.blockentity.machine.BlockEntityLaunchpadLambda;
import com.hbm.blocks.multiblock.BlockMultiblockCore;
import com.hbm.lib.crankshaft.ConcurrentRenderStateExtraction;
import com.hbm.main.ResourceManager;
import com.hbm.render.loader.HFRWavefrontObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/**
 * Moving parts of the Lambda launch pad; the static "Silo" is part of the core's block model.
 * The GL clip planes of the original are applied per part as model-space planes.
 */
public final class RenderLaunchpadLambda
        implements BlockEntityRenderer<BlockEntityLaunchpadLambda, RenderLaunchpadLambda.State>,
                ConcurrentRenderStateExtraction {

    private static final HFRWavefrontObject MODEL = ResourceManager.launchpad_lambda;
    private static final RenderType PAD =
            RenderTypes.entityCutoutCull(ResourceManager.launchpad_lambda_tex);
    private static final RenderType ROCKET =
            RenderTypes.entityCutoutCull(ResourceManager.lambda_rocket_tex);

    private static final int DOOR_LEFT = MODEL.partId("DoorLeft");
    private static final int DOOR_RIGHT = MODEL.partId("DoorRight");
    private static final int ERECTOR = MODEL.partId("Erector");
    private static final int ROTOR = MODEL.partId("Rotor");
    private static final int PIVOT_UPPER_1 = MODEL.partId("PivotUpper1");
    private static final int CLAMP_UPPER_1 = MODEL.partId("ClampUpper1");
    private static final int PIVOT_LOWER_1 = MODEL.partId("PivotLower1");
    private static final int CLAMP_LOWER_1 = MODEL.partId("ClampLower1");
    private static final int PIVOT_UPPER_2 = MODEL.partId("PivotUpper2");
    private static final int CLAMP_UPPER_2 = MODEL.partId("ClampUpper2");
    private static final int PIVOT_LOWER_2 = MODEL.partId("PivotLower2");
    private static final int CLAMP_LOWER_2 = MODEL.partId("ClampLower2");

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
    public AABB getRenderBoundingBox(BlockEntityLaunchpadLambda pad) {
        BlockPos pos = pad.getBlockPos();
        return new AABB(
                pos.getX() - 7,
                pos.getY(),
                pos.getZ() - 7,
                pos.getX() + 8,
                pos.getY() + 30,
                pos.getZ() + 8);
    }

    @Override
    public void extractRenderState(
            BlockEntityLaunchpadLambda pad,
            State state,
            float partialTicks,
            Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(
                pad, state, partialTicks, camera, breakProgress);
        state.rotation =
                switch (pad.getBlockState().getValue(BlockMultiblockCore.FACING)) {
                    case NORTH -> 90F;
                    case WEST -> 180F;
                    case SOUTH -> 270F;
                    default -> 0F;
                };
        state.doors = pad.getInterpPos(BlockEntityLaunchpadLambda.INDEX_DOORS, partialTicks);
        state.erector =
                pad.getInterpPos(BlockEntityLaunchpadLambda.INDEX_ERECTOR, partialTicks) - 25F;
        state.rotor = pad.getInterpPos(BlockEntityLaunchpadLambda.INDEX_ROTOR, partialTicks);
        state.clamps = pad.getInterpPos(BlockEntityLaunchpadLambda.INDEX_CLAMPS, partialTicks);
        state.pistons = pad.getInterpPos(BlockEntityLaunchpadLambda.INDEX_PISTONS, partialTicks);
        state.renderRocket = pad.erecting || pad.erected;
        state.rocketFixed = pad.erected;
    }

    @Override
    public void submit(
            State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = state.lightCoords;
        pose.pushPose();
        pose.translate(0.5D, 0D, 0.5D);
        pose.mulPose(Axis.YP.rotationDegrees(state.rotation));

        if (state.rocketFixed) {
            pose.pushPose();
            pose.translate(0D, 2D, 0D);
            pose.mulPose(Axis.YP.rotationDegrees(-state.rotation));
            collector.submitCustomGeometry(
                    pose,
                    ROCKET,
                    (p, buffer) -> ResourceManager.lambda_rocket.render(p, buffer, light, -1));
            pose.popPose();
        }

        // the frame the clip planes are given in
        Matrix4f inverseBase = new Matrix4f(pose.last().pose()).invert();

        pose.pushPose();
        pose.translate(0D, 0D, state.doors);
        clipped(pose, collector, inverseBase, light, PAD, DOOR_LEFT, 0F, 0F, -1F, 6F);
        pose.popPose();

        pose.pushPose();
        pose.translate(0D, 0D, -state.doors);
        clipped(pose, collector, inverseBase, light, PAD, DOOR_RIGHT, 0F, 0F, 1F, 6F);
        pose.popPose();

        // everything from here on is clipped below 0.25 above the silo floor
        pose.translate(0D, state.erector, 0D);
        clipped(pose, collector, inverseBase, light, PAD, ERECTOR, 0F, 1F, 0F, -0.25F);

        pose.translate(0D, 13.25D, 0D);
        pose.mulPose(Axis.XP.rotationDegrees(state.rotor));
        pose.translate(0D, -13.25D, 0D);

        clipped(pose, collector, inverseBase, light, PAD, ROTOR, 0F, 1F, 0F, -0.25F);

        pose.pushPose();
        pose.translate(3.5D, 19.75D, 0D);
        pose.mulPose(Axis.ZP.rotationDegrees(-state.clamps));
        pose.translate(-3.5D, -19.75D, 0D);
        clipped(pose, collector, inverseBase, light, PAD, PIVOT_UPPER_1, 0F, 1F, 0F, -0.25F);
        pose.translate(state.pistons, 0D, 0D);
        clipped(pose, collector, inverseBase, light, PAD, CLAMP_UPPER_1, 0F, 1F, 0F, -0.25F);
        pose.popPose();

        pose.pushPose();
        pose.translate(3.5D, 6.75D, 0D);
        pose.mulPose(Axis.ZP.rotationDegrees(state.clamps));
        pose.translate(-3.5D, -6.75D, 0D);
        clipped(pose, collector, inverseBase, light, PAD, PIVOT_LOWER_1, 0F, 1F, 0F, -0.25F);
        pose.translate(state.pistons, 0D, 0D);
        clipped(pose, collector, inverseBase, light, PAD, CLAMP_LOWER_1, 0F, 1F, 0F, -0.25F);
        pose.popPose();

        pose.pushPose();
        pose.translate(-3.5D, 19.75D, 0D);
        pose.mulPose(Axis.ZP.rotationDegrees(state.clamps));
        pose.translate(3.5D, -19.75D, 0D);
        clipped(pose, collector, inverseBase, light, PAD, PIVOT_UPPER_2, 0F, 1F, 0F, -0.25F);
        pose.translate(-state.pistons, 0D, 0D);
        clipped(pose, collector, inverseBase, light, PAD, CLAMP_UPPER_2, 0F, 1F, 0F, -0.25F);
        pose.popPose();

        pose.pushPose();
        pose.translate(-3.5D, 6.75D, 0D);
        pose.mulPose(Axis.ZP.rotationDegrees(-state.clamps));
        pose.translate(3.5D, -6.75D, 0D);
        clipped(pose, collector, inverseBase, light, PAD, PIVOT_LOWER_2, 0F, 1F, 0F, -0.25F);
        pose.translate(-state.pistons, 0D, 0D);
        clipped(pose, collector, inverseBase, light, PAD, CLAMP_LOWER_2, 0F, 1F, 0F, -0.25F);
        pose.popPose();

        pose.translate(0D, 2D, 0D);

        if (state.renderRocket && !state.rocketFixed) {
            pose.mulPose(Axis.YP.rotationDegrees(-state.rotation));
            float[] plane = modelPlane(pose, inverseBase, 0F, 1F, 0F, -0.25F);
            for (int i = 0; i < ResourceManager.lambda_rocket.groups.length; i++) {
                int group = i;
                collector.submitCustomGeometry(
                        pose,
                        ROCKET,
                        (p, buffer) ->
                                ResourceManager.lambda_rocket.renderPartClipped(
                                        p,
                                        buffer,
                                        light,
                                        -1,
                                        group,
                                        plane[0],
                                        plane[1],
                                        plane[2],
                                        plane[3]));
            }
        }

        pose.popPose();
    }

    /**
     * Renders a part clipped by the GL-style plane {@code a*x + b*y + c*z + d >= 0}, given in the
     * frame whose inverse is {@code inverseBase}.
     */
    private static void clipped(
            PoseStack pose,
            SubmitNodeCollector collector,
            Matrix4f inverseBase,
            int light,
            RenderType type,
            int part,
            float a,
            float b,
            float c,
            float d) {
        float[] plane = modelPlane(pose, inverseBase, a, b, c, d);
        collector.submitCustomGeometry(
                pose,
                type,
                (p, buffer) ->
                        MODEL.renderPartClipped(
                                p, buffer, light, -1, part, plane[0], plane[1], plane[2], plane[3]));
    }

    /**
     * The clip plane in the part's model space, in the form GroupObject.emitClipped takes
     * ({@code n.p - d >= 0}).
     */
    private static float[] modelPlane(
            PoseStack pose, Matrix4f inverseBase, float a, float b, float c, float d) {
        // model -> clip frame
        Matrix4f m = new Matrix4f(inverseBase).mul(pose.last().pose());
        // plane' = M^T * plane (JOML: mCR is column C, row R)
        float na = m.m00() * a + m.m01() * b + m.m02() * c + m.m03() * d;
        float nb = m.m10() * a + m.m11() * b + m.m12() * c + m.m13() * d;
        float nc = m.m20() * a + m.m21() * b + m.m22() * c + m.m23() * d;
        float nd = m.m30() * a + m.m31() * b + m.m32() * c + m.m33() * d;
        return new float[] {na, nb, nc, -nd};
    }

    public static final class State extends BlockEntityRenderState {
        float rotation;
        double doors;
        double erector;
        float rotor;
        float clamps;
        double pistons;
        boolean renderRocket;
        boolean rocketFixed;
    }
}
