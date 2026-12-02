// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.neoforge.client;

import com.hbm.render.world.RenderSkyEffects;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Hooks the original's RenderSkyEffects (ClientTickEvent START + RenderWorldLastEvent). */
final class NeoForgeSkyEffects {
    private NeoForgeSkyEffects() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(
                (ClientTickEvent.Pre event) -> RenderSkyEffects.RENDER_INSTANCE.clientTick());
        // backport: RenderWorldLastEvent -> the stage DE's other world overlays use; the main
        // buffer source is flushed by LevelRenderer afterwards
        NeoForge.EVENT_BUS.addListener(NeoForgeSkyEffects::drawSkyFlashes);
        NeoForge.EVENT_BUS.addListener(
                (ClientPlayerNetworkEvent.LoggingOut event) ->
                        RenderSkyEffects.RENDER_INSTANCE.clearRenderers());
    }

    private static void drawSkyFlashes(RenderLevelStageEvent event) {
        if (!(RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES == event.getStage())) return;
        Minecraft mc = Minecraft.getInstance();
        RenderSkyEffects.RENDER_INSTANCE.onRenderWorldLast(
                event.getPoseStack(),
                mc.renderBuffers().bufferSource(),
                event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }
}
