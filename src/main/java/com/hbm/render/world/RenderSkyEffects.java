// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.render.world;

import com.hbm.render.world.skyfx.SkyEffect;
import com.hbm.render.world.skyfx.SkyEffectSatDebris;
import com.hbm.render.world.skyfx.SkyEffectSatExplosion;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

public class RenderSkyEffects {

    public static final RenderSkyEffects RENDER_INSTANCE = new RenderSkyEffects();

    protected @Nullable ResourceKey<Level> activeDimension = Level.OVERWORLD;

    protected List<SkyEffect> effectList = new ArrayList<>();

    /// EXTERNAL ///
    public void addEffect(SkyEffect fx) {
        if (fx.world.dimension() != activeDimension) return;
        effectList.add(fx);
    }

    /** ASATCreator.makeParticle of the original: a satellite blown up somewhere in the sky */
    public static void makeASAT(Level world) {
        RandomSource rand = world.getRandom();

        double x = rand.nextGaussian() * 100;
        double z = rand.nextGaussian() * 100;

        int fragCount = 5 + rand.nextInt(10);
        float initAngle = rand.nextFloat() * 360;

        for (int i = 0; i < fragCount; i++) {
            SkyEffect fx =
                    new SkyEffectSatDebris(world)
                            .withPos(x, 250, z)
                            .withAngleMotion(
                                    initAngle + rand.nextFloat() * 180,
                                    15 + rand.nextFloat() * 15,
                                    0.1);
            RENDER_INSTANCE.addEffect(fx);
        }

        SkyEffect fx = new SkyEffectSatExplosion(world).withPos(x, 250, z);
        RENDER_INSTANCE.addEffect(fx);
    }

    /// EVENT HANDLING ///
    public void clientTick() {

        Minecraft mc = Minecraft.getInstance();

        if (!mc.isPaused() && mc.level != null) {
            effectList.removeIf(SkyEffect::getExpired);

            for (SkyEffect fx : effectList) fx.updateTick();
        }
    }

    public void onRenderWorldLast(PoseStack pose, MultiBufferSource buffers, float interp) {

        Level world = Minecraft.getInstance().level;
        if (world == null) return;

        if (world.dimension() != activeDimension) {
            this.activeDimension = world.dimension();
            this.clearRenderers();
        }

        updateRenderer(pose, buffers, interp);
    }

    /// UPDATE TICKERS ///
    public void clearRenderers() {
        effectList.clear();
    }

    public void updateRenderer(PoseStack pose, MultiBufferSource buffers, float interp) {
        for (SkyEffect fx : effectList) {
            fx.renderTick(pose, buffers, interp);
        }
    }
}
