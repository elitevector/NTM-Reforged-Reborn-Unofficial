// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.client.gui;

import com.hbm.backport.client.gui.GuiGraphicsExtractor;
import com.hbm.backport.client.gui.input.MouseButtonEvent;
import com.hbm.backport.client.rendertype.RenderPipelines;
import com.hbm.blockentity.machine.BlockEntityLaunchpadLambda;
import com.hbm.blockentity.machine.BlockEntityLaunchpadSoyuz;
import com.hbm.inventory.container.MenuLaunchpadLambda;
import com.hbm.lib.Library;
import com.hbm.packet.PacketWire;
import com.hbm.packet.toserver.NbtControlPayload;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class ScreenLaunchpadLambda extends ScreenInfoContainer<MenuLaunchpadLambda> {

    private static final ResourceLocation TEXTURE =
            Library.id("textures/gui/machine/gui_launchpad_lambda.png");

    public ScreenLaunchpadLambda(MenuLaunchpadLambda menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 226);
        inventoryLabelX = 8;
        inventoryLabelY = imageHeight - 96 + 2;
    }

    private BlockEntityLaunchpadLambda pad() {
        return menu.blockEntity();
    }

    @Override
    protected boolean drawTitle() {
        return false;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        BlockEntityLaunchpadLambda launcher = pad();
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TEXTURE,
                0,
                0,
                0,
                0,
                imageWidth,
                imageHeight,
                256,
                256);

        int power = (int) (launcher.power * 52 / BlockEntityLaunchpadLambda.MAX_POWER);
        blit(graphics, 89, 78 - power, 194, 52 - power, 16, power);

        blit(
                graphics,
                34 + (launcher.autolaunch ? 18 : 0),
                43,
                210 + (launcher.autolaunch ? 18 : 0),
                26,
                18,
                18);

        blit(graphics, 112, 13, launcher.hasJetFuel() ? 210 : 216, 0, 6, 8);
        blit(graphics, 130, 13, launcher.hasOxidizer() ? 210 : 216, 0, 6, 8);
        blit(
                graphics,
                94,
                13,
                launcher.power >= BlockEntityLaunchpadLambda.CONSUMPTION ? 210 : 216,
                0,
                6,
                8);

        if (launcher.countdown > 0) blit(graphics, 43, 70, 210, 44, 18, 18);

        if (!launcher.hasRocketLoaded()) blit(graphics, 34, 16, 210, 8, 18, 18);
        else blit(graphics, 34, 16, 228, 8, 18, 18);

        ItemStack satellite = launcher.getItem(1);
        if (satellite.isEmpty() || BlockEntityLaunchpadSoyuz.needsOrbiter(satellite))
            blit(graphics, 52, 16, 210, 8, 18, 18);
        else blit(graphics, 52, 16, 228, 8, 18, 18);

        drawFluidBar(graphics, 107, 26, 16, 52, launcher.fuelTank);
        drawFluidBar(graphics, 125, 26, 16, 52, launcher.oxidizerTank);
        drawFluidGaugeInfo(graphics, mouseX, mouseY, 107, 26, 16, 52, launcher.fuelTank);
        drawFluidGaugeInfo(graphics, mouseX, mouseY, 125, 26, 16, 52, launcher.oxidizerTank);
        drawElectricityInfo(
                graphics,
                mouseX,
                mouseY,
                89,
                26,
                16,
                52,
                launcher.power,
                BlockEntityLaunchpadLambda.MAX_POWER);

        drawCustomInfoStat(
                graphics, mouseX, mouseY, 34, 43, 18, 18, lineArray("desc.gui.lambda.manual"));
        drawCustomInfoStat(
                graphics, mouseX, mouseY, 52, 43, 18, 18, lineArray("desc.gui.lambda.auto"));

        super.extractLabels(graphics, mouseX, mouseY);
        status(graphics, launcher);
    }

    private static void blit(
            GuiGraphicsExtractor graphics, int x, int y, int u, int v, int width, int height) {
        graphics.blit(
                RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, u, v, width, height, 256, 256);
    }

    private void status(GuiGraphicsExtractor graphics, BlockEntityLaunchpadLambda launcher) {
        if (launcher.erected && launcher.countdown > 0) {

            int countdown = launcher.countdown;

            String secs = "" + countdown / 20;
            String cents = "" + (countdown % 20) * 5;
            if (secs.length() == 1) secs = "0" + secs;
            if (cents.length() == 1) cents += "0";

            graphics.text(font, Component.literal(secs + ":" + cents), 40, 103, 0xFFFF0000, false);

        } else if (!launcher.hasRocketLoaded()) {
            constrainedLabel(graphics, "desc.gui.soyuz.idle", 53, 107, 0xFF0000);
        } else if (!launcher.erected) {
            constrainedLabel(graphics, "desc.gui.soyuz.loading", 53, 107, 0xFF8000);
        } else {
            constrainedLabel(graphics, "desc.gui.soyuz.ready", 53, 107, 0x00FF00);
        }
    }

    private void constrainedLabel(
            GuiGraphicsExtractor graphics, String key, int x, int y, int color) {
        Component label = Component.translatable(key);
        float scale = Math.min(1F, 22F / font.width(label));
        graphics.pose().pushMatrix();
        graphics.pose().scale(scale, scale);
        graphics.text(
                font,
                label,
                (int) (x / scale - font.width(label) / 2F),
                (int) (y / scale - font.lineHeight / 2F),
                0xFF000000 | color,
                false);
        graphics.pose().popMatrix();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean handled = super.mouseClicked(event, doubleClick);
        if (click(event, 34, 43, "auto", false)) return true;
        if (click(event, 52, 43, "auto", true)) return true;
        if (pad().erected && click(event, 43, 70, "launch", true)) return true;
        return handled;
    }

    private boolean click(MouseButtonEvent event, int x, int y, String key, boolean value) {
        if (!checkClick((int) event.x(), (int) event.y(), x, y, 18, 18)) return false;
        playClick();
        CompoundTag data = new CompoundTag();
        data.putBoolean(key, value);
        PacketWire.sendToServer(new NbtControlPayload(pad().getBlockPos(), data));
        return true;
    }
}
