// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.render.world.skyfx;

import com.hbm.backport.client.rendertype.RenderTypes;
import com.hbm.render.util.Vertices;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.Level;

public class SkyEffectSatDebris extends SkyEffect {

    protected int lifetime;
    protected int burnDelay;

    public SkyEffectSatDebris(Level world) {
        super(world);

        this.lifetime = 900 + world.getRandom().nextInt(300);
        this.burnDelay = 200 + world.getRandom().nextInt(200);
    }

    @Override
    public void updateTick() {
        super.updateTick();

        if (this.ticksExisted > lifetime) this.expire();
    }

    @Override
    public void renderTick(PoseStack pose, MultiBufferSource buffers, float interp) {

        pose.pushPose();

        double x = prevPosX + (posX - prevPosX) * interp;
        double y = prevPosY + (posY - prevPosY) * interp;
        double z = prevPosZ + (posZ - prevPosZ) * interp;

        float angleYaw = prevYaw + (yaw - prevYaw) * interp;
        float anglePitch = prevPitch + (pitch - prevPitch) * interp;

        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotationDegrees(angleYaw));
        pose.mulPose(Axis.ZP.rotationDegrees(anglePitch + 45));

        int dark = 0x404040;
        int light = 0xffffff;
        float length = 10;
        float widthB = 0.02F;
        float widthF = 0.25F;
        double alpha =
                ticksExisted < burnDelay
                        ? 0D
                        : ticksExisted > lifetime - 100
                                ? 1D - (ticksExisted - lifetime + 100) / 100D
                                : (ticksExisted - burnDelay) / (double) burnDelay;
        int alphaI = Math.max(0, Math.min(255, (int) (alpha * 255)));
        int d = alphaI << 24 | dark;
        int l = alphaI << 24 | light;

        // backport: Tessellator quads without texture, alpha blend, no cull -> debug quads
        VertexConsumer tess = buffers.getBuffer(RenderTypes.debugQuads());
        PoseStack.Pose p = pose.last();

        quad(tess, p, d, length, widthB, -widthB, length, widthB, widthB, l, 0, widthF, widthF, 0, widthF, -widthF);
        quad(tess, p, d, length, -widthB, -widthB, length, -widthB, widthB, l, 0, -widthF, widthF, 0, -widthF, -widthF);
        quad(tess, p, d, length, -widthB, widthB, length, widthB, widthB, l, 0, widthF, widthF, 0, -widthF, widthF);
        quad(tess, p, d, length, -widthB, -widthB, length, widthB, -widthB, l, 0, widthF, -widthF, 0, -widthF, -widthF);
        Vertices.emit(tess, p, length, widthB, widthB, d);
        Vertices.emit(tess, p, length, widthB, -widthB, d);
        Vertices.emit(tess, p, length, -widthB, -widthB, d);
        Vertices.emit(tess, p, length, -widthB, widthB, d);
        Vertices.emit(tess, p, 0, widthF, widthF, l);
        Vertices.emit(tess, p, 0, widthF, -widthF, l);
        Vertices.emit(tess, p, 0, -widthF, -widthF, l);
        Vertices.emit(tess, p, 0, -widthF, widthF, l);

        pose.popPose();
    }

    private static void quad(
            VertexConsumer tess,
            PoseStack.Pose p,
            int c0,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            int c1,
            float x2, float y2, float z2,
            float x3, float y3, float z3) {
        Vertices.emit(tess, p, x0, y0, z0, c0);
        Vertices.emit(tess, p, x1, y1, z1, c0);
        Vertices.emit(tess, p, x2, y2, z2, c1);
        Vertices.emit(tess, p, x3, y3, z3, c1);
    }
}
