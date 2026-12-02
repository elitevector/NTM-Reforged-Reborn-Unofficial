// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.client.gui;

import com.hbm.blockentity.machine.BlockEntityHeaterOilburner;
import com.hbm.inventory.container.MenuMachineOilburner;
import com.hbm.inventory.fluid.NTMFluidProperties;
import com.hbm.inventory.fluid.trait.FT_Flammable;
import com.hbm.lib.Library;
import com.hbm.packet.PacketWire;
import com.hbm.packet.toserver.NbtControlPayload;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import com.hbm.backport.client.gui.GuiGraphicsExtractor;
import com.hbm.backport.client.gui.input.MouseButtonEvent;
import com.hbm.backport.client.rendertype.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluid;

public class ScreenMachineOilburner extends ScreenInfoContainer<MenuMachineOilburner> {

    private static final ResourceLocation TEXTURE = Library.id("textures/gui/machine/gui_oilburner.png");

    private static final int TANK_X = 44, TANK_Y = 17, TANK_W = 16, TANK_H = 52;
    private static final int HEAT_X = 116, HEAT_Y = 17, HEAT_W = 16, HEAT_H = 52;
    private static final int FLAME_X = 79, FLAME_Y = 34, FLAME_W = 18, FLAME_H = 18;
    private static final int ON_X = 70, ON_Y = 54, ON_W = 35, ON_H = 14;
    private static final int TOGGLE_X = 80, TOGGLE_Y = 54, TOGGLE_W = 16, TOGGLE_H = 14;
    private static final int SLIDER_X = 70, SLIDER_Y = 23, SLIDER_W = 36, SLIDER_H = 8;

    private int burnRate;
    private boolean usingSlider = false;

    public ScreenMachineOilburner(MenuMachineOilburner menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 203);
        this.titleLabelY = 6;
        this.inventoryLabelY = this.imageHeight - 96 + 2;
        this.burnRate = menu.blockEntity().burnRate;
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

        BlockEntityHeaterOilburner be = burner();

        if (usingSlider) {
            int dragged =
                    Mth.clamp((mouseX - leftPos - SLIDER_X) * be.maxBurnRate / 32, 1, be.maxBurnRate);
            if (dragged != this.burnRate) {
                this.burnRate = dragged;
                CompoundTag data = new CompoundTag();
                data.putInt("burnRate", dragged);
                send(data);
            }
        }

        int i = be.heatEnergy * HEAT_H / Math.max(be.maxHeatEnergy, 1);
        if (i > 0) {
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    TEXTURE,
                    HEAT_X,
                    HEAT_Y + (HEAT_H - i),
                    194,
                    HEAT_H - i,
                    HEAT_W,
                    i,
                    256,
                    256);
        }

        int j = (this.burnRate - 1) * 32 / Math.max(be.maxBurnRate - 1, 1);
        if (j > 32) { // If an upgrade has been removed, the cached burn rate may be greater than the new max
            j = 32;
            this.burnRate = be.burnRate;
        }
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TEXTURE,
                SLIDER_X + 1 + j,
                SLIDER_Y,
                210,
                14,
                4,
                8,
                256,
                256);

        Fluid type = be.tank.getTankType();
        FT_Flammable trait = NTMFluidProperties.getTrait(type, FT_Flammable.class);

        if (be.isOn) {
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    TEXTURE,
                    ON_X,
                    ON_Y,
                    210,
                    0,
                    ON_W,
                    ON_H,
                    256,
                    256);
            if (trait != null && be.tank.getFill() > 0) {
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        TEXTURE,
                        FLAME_X,
                        FLAME_Y,
                        176,
                        0,
                        FLAME_W,
                        FLAME_H,
                        256,
                        256);
            }
        }

        drawFluidBar(graphics, TANK_X, TANK_Y, TANK_W, TANK_H, be.tank);
        drawFluidGaugeInfo(graphics, mouseX, mouseY, TANK_X, TANK_Y, TANK_W, TANK_H, be.tank);

        if (checkClick(mouseX, mouseY, HEAT_X, HEAT_Y, HEAT_W, HEAT_H)) {
            drawCustomInfoStat(
                    graphics,
                    mouseX,
                    mouseY,
                    HEAT_X,
                    HEAT_Y,
                    HEAT_W,
                    HEAT_H,
                    List.of(
                            Component.literal(
                                    String.format(Locale.US, "%,d", be.heatEnergy)
                                            + " / "
                                            + String.format(
                                                    Locale.US,
                                                    "%,d",
                                                    be.maxHeatEnergy)
                                            + " TU")));
        }

        if (usingSlider || checkClick(mouseX, mouseY, SLIDER_X, SLIDER_Y, SLIDER_W, SLIDER_H)) {
            graphics.setComponentTooltipForNextFrame(
                    this.font,
                    List.of(Component.literal(this.burnRate + " mB/t")),
                    Mth.clamp(mouseX, leftPos + SLIDER_X, leftPos + SLIDER_X + SLIDER_W),
                    Mth.clamp(mouseY, topPos + SLIDER_Y, topPos + SLIDER_Y + SLIDER_H));
        }

        if (trait != null && checkClick(mouseX, mouseY, FLAME_X, FLAME_Y, FLAME_W, FLAME_H)) {
            int heat = (int) (trait.getHeatEnergy() * this.burnRate / 1000L);
            drawCustomInfoStat(
                    graphics,
                    mouseX,
                    mouseY,
                    FLAME_X,
                    FLAME_Y,
                    FLAME_W,
                    FLAME_H,
                    List.of(
                            Component.literal(String.format(Locale.US, "%,d", heat) + " TU/t")
                                    .withStyle(ChatFormatting.YELLOW),
                            Component.literal(
                                            String.format(
                                                            Locale.US,
                                                            "%,d",
                                                            heat * SharedConstants.TICKS_PER_SECOND)
                                                    + " TU/s")
                                    .withStyle(ChatFormatting.YELLOW)));
        }

        drawCustomInfoStat(
                graphics,
                mouseX,
                mouseY,
                ON_X,
                ON_Y,
                ON_W,
                ON_H + 1,
                List.of(Component.translatable("desc.gui.machineCombustionEngine.ignition")));

        super.extractLabels(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0
                && checkClick(
                        (int) event.x(), (int) event.y(), TOGGLE_X, TOGGLE_Y, TOGGLE_W, TOGGLE_H)) {
            CompoundTag data = new CompoundTag();
            data.putBoolean("toggle", true);
            send(data);
            playClick();
            return true;
        }
        if (event.button() == 0
                && checkClick(
                        (int) event.x(), (int) event.y(), SLIDER_X, SLIDER_Y, SLIDER_W, SLIDER_H)) {
            usingSlider = true;
            playClick();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (usingSlider) {
            usingSlider = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    private void send(CompoundTag data) {
        BlockPos pos = menu.blockEntity().getBlockPos();
        PacketWire.sendToServer(new NbtControlPayload(pos, data));
    }

    private BlockEntityHeaterOilburner burner() {
        return menu.blockEntity();
    }
}
