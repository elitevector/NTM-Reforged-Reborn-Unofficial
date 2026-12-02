// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.render.world.skyfx;

import com.hbm.client.render.ParticleRenderTypes;
import com.hbm.lib.Library;
import com.hbm.render.util.Vertices;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

public class SkyEffectSatExplosion extends SkyEffect {

    private static final ResourceLocation flashtex = Library.id("textures/particle/flare.png");
    private static final ResourceLocation wavetex = Library.id("textures/particle/shockwave.png");

    public SkyEffectSatExplosion(Level world) {
        super(world);
    }

    @Override
    public void updateTick() {
        super.updateTick();

        if (this.ticksExisted >= 200) this.expire();
    }

    @Override
    public void renderTick(PoseStack pose, MultiBufferSource buffers, float interp) {

        double x = prevPosX + (posX - prevPosX) * interp;
        double y = prevPosY + (posY - prevPosY) * interp;
        double z = prevPosZ + (posZ - prevPosZ) * interp;

        double waveSize = (ticksExisted + interp) / 200D * 15;
        double flashSize = 15D - (ticksExisted + interp) / 100F;
        double arcSize = (ticksExisted + interp) / 2.5D + 10;
        float waveAlpha = 1F - (ticksExisted + interp) / 200F;
        float flashAlpha = 1F - (ticksExisted + interp) / 200F;
        float arcAlpha = 1F - (ticksExisted + interp) / 40F;

        PoseStack.Pose p = pose.last();

        // backport: additive (SRC_ALPHA, ONE) textured quads -> the no-fog flash render type
        VertexConsumer tess = buffers.getBuffer(ParticleRenderTypes.flashNoFog(wavetex));
        square(tess, p, x, y, z, waveSize, color(waveAlpha * 0.5F));

        y -= 1;

        tess = buffers.getBuffer(ParticleRenderTypes.flashNoFog(flashtex));
        square(tess, p, x, y, z, flashSize, color(flashAlpha));
        square(tess, p, x, y, z, arcSize, color(arcAlpha));
    }

    private static int color(float alpha) {
        int a = (int) (Math.max(0F, Math.min(1F, alpha)) * 255F);
        return a << 24 | 0xFFFFFF;
    }

    private static void square(
            VertexConsumer tess, PoseStack.Pose p, double x, double y, double z, double size, int color) {
        int light = LightTexture.FULL_BRIGHT;
        Vertices.emit(tess, p, (float) (x - size), (float) y, (float) (z - size), color, 0, 0, light, 0F, 1F, 0F);
        Vertices.emit(tess, p, (float) (x + size), (float) y, (float) (z - size), color, 1, 0, light, 0F, 1F, 0F);
        Vertices.emit(tess, p, (float) (x + size), (float) y, (float) (z + size), color, 1, 1, light, 0F, 1F, 0F);
        Vertices.emit(tess, p, (float) (x - size), (float) y, (float) (z + size), color, 0, 1, light, 0F, 1F, 0F);
    }
}
