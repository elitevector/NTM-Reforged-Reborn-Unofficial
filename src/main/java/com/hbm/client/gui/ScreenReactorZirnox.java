// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.client.gui;

import com.hbm.blockentity.machine.BlockEntityReactorZirnox;
import com.hbm.inventory.container.MenuReactorZirnox;
import com.hbm.lib.Library;
import com.hbm.packet.PacketWire;
import com.hbm.packet.toserver.NbtControlPayload;
import java.util.List;
import com.hbm.backport.client.gui.GuiGraphicsExtractor;
import com.hbm.backport.client.gui.input.MouseButtonEvent;
import com.hbm.backport.client.rendertype.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class ScreenReactorZirnox extends ScreenInfoContainer<MenuReactorZirnox> {

    private static final ResourceLocation TEXTURE = Library.id("textures/gui/reactors/gui_zirnox.png");

    public ScreenReactorZirnox(MenuReactorZirnox menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 230, 251);
        this.inventoryLabelX = 35;
        this.inventoryLabelY = this.imageHeight - 96 + 2;
    }

    // PR #3535: the reworked GUI has no title
    @Override
    protected boolean drawTitle() {
        return false;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TEXTURE,
                0,
                0,
                0.0F,
                0.0F,
                imageWidth,
                imageHeight,
                256,
                256);

        BlockEntityReactorZirnox be = be();
        if (be != null) {
            SmoothGaugeElement.draw(
                    graphics,
                    162,
                    112,
                    (double) be.carbonDioxide.getFill() / be.carbonDioxide.getMaxFill(),
                    5,
                    2,
                    1,
                    0x7F0000,
                    0);
            SmoothGaugeElement.draw(graphics, 198, 14, be.heat / 100_000D, 5, 2, 1, 0x7F0000, 0);
            SmoothGaugeElement.draw(
                    graphics, 198, 34, be.pressure / 100_000D, 5, 2, 1, 0x7F0000, 0);

            if (be.isOn) {
                for (int x = 0; x < 4; x++)
                    for (int y = 0; y < 4; y++)
                        graphics.blit(
                                RenderPipelines.GUI_TEXTURED,
                                TEXTURE,
                                9 + 36 * x,
                                9 + 36 * y,
                                230,
                                16,
                                18,
                                18,
                                256,
                                256);
                for (int x = 0; x < 3; x++)
                    for (int y = 0; y < 3; y++)
                        graphics.blit(
                                RenderPipelines.GUI_TEXTURED,
                                TEXTURE,
                                27 + 36 * x,
                                27 + 36 * y,
                                230,
                                16,
                                18,
                                18,
                                256,
                                256);
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED, TEXTURE, 156, 6, 230, 34, 18, 18, 256, 256);
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED, TEXTURE, 157, 26, 230, 0, 16, 16, 256, 256);
            }

            drawCustomInfoStat(
                    graphics,
                    mouseX,
                    mouseY,
                    189,
                    5,
                    18,
                    18,
                    List.of(
                            Component.translatable("desc.gui.reactorZirnox.temperature"),
                            Component.literal(
                                    "   " + Math.round(be.heat * 0.00001 * 780 + 20) + "°C")));
            drawCustomInfoStat(
                    graphics,
                    mouseX,
                    mouseY,
                    189,
                    25,
                    18,
                    18,
                    List.of(
                            Component.translatable("desc.gui.reactorZirnox.pressure"),
                            Component.literal(
                                    "   " + Math.round(be.pressure * 0.00001 * 30) + " bar")));
            drawFluidGaugeInfo(graphics, mouseX, mouseY, 154, 56, 52, 16, be.steam);
            drawFluidGaugeInfo(graphics, mouseX, mouseY, 154, 74, 52, 16, be.water);
            drawFluidGaugeInfo(graphics, mouseX, mouseY, 153, 103, 18, 18, be.carbonDioxide);

            drawInfoPanel(graphics, -16, 36, 16, 16, 2);
            drawInfoPanel(graphics, -16, 52, 16, 16, 3);
            if (be.water.getFill() <= 0) drawInfoPanel(graphics, -16, 68, 16, 16, 6);
            if (be.carbonDioxide.getFill() <= 4000) drawInfoPanel(graphics, -16, 84, 16, 16, 6);
            drawCustomInfoStat(
                    graphics,
                    mouseX,
                    mouseY,
                    -16,
                    36,
                    16,
                    16,
                    -8,
                    52,
                    lineArray("desc.gui.zirnox.coolant"));
            drawCustomInfoStat(
                    graphics,
                    mouseX,
                    mouseY,
                    -16,
                    52,
                    16,
                    16,
                    -8,
                    68,
                    lineArray("desc.gui.zirnox.pressure"));
            if (be.water.getFill() <= 0) {
                drawCustomInfoStat(
                        graphics,
                        mouseX,
                        mouseY,
                        -16,
                        68,
                        16,
                        16,
                        -8,
                        84,
                        lineArray("desc.gui.zirnox.warning1"));
            }
            if (be.carbonDioxide.getFill() < 4000) {
                drawCustomInfoStat(
                        graphics,
                        mouseX,
                        mouseY,
                        -16,
                        84,
                        16,
                        16,
                        -8,
                        100,
                        lineArray("desc.gui.zirnox.warning2"));
            }

            drawFluidBarH(graphics, 154, 56, 52, 16, be.steam);
            drawFluidBarH(graphics, 154, 74, 52, 16, be.water);
        }

        super.extractLabels(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int mx = (int) event.x(), my = (int) event.y();
            if (checkClick(mx, my, 157, 26, 16, 16)) {
                sendControl("control");
                playClick();
                return true;
            }
            if (checkClick(mx, my, 189, 103, 36, 36)) {
                sendControl("vent");
                playClick();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void sendControl(String key) {
        BlockPos core = corePos();
        if (core == null) return;
        CompoundTag data = new CompoundTag();
        data.putBoolean(key, true);
        PacketWire.sendToServer(new NbtControlPayload(core, data));
    }

    private BlockPos corePos() {
        return menu.blockEntity().getBlockPos();
    }

    private BlockEntityReactorZirnox be() {
        return menu.blockEntity();
    }
}
