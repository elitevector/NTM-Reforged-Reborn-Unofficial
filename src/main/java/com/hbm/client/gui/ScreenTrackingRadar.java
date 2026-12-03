// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.client.gui;

import com.hbm.backport.client.gui.GuiGraphicsExtractor;
import com.hbm.backport.client.gui.input.MouseButtonEvent;
import com.hbm.backport.client.rendertype.RenderPipelines;
import com.hbm.blockentity.machine.BlockEntityMachineTrackingRadar;
import com.hbm.inventory.container.MenuTrackingRadar;
import com.hbm.lib.Library;
import com.hbm.packet.PacketWire;
import com.hbm.packet.toserver.NbtControlPayload;
import com.hbm.saveddata.satellites.SatelliteType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class ScreenTrackingRadar extends ScreenInfoContainer<MenuTrackingRadar> {

    private static final ResourceLocation TEXTURE =
            Library.id("textures/gui/machine/gui_tracking_radar.png");

    protected int scrollIndex = 0;
    protected int scrollBounds = 1;
    protected boolean draggingScroll = false;

    public ScreenTrackingRadar(MenuTrackingRadar menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 256, 240);
        this.titleLabelY = 6;
        this.inventoryLabelX = 48;
        this.inventoryLabelY = this.imageHeight - 96 + 2;
    }

    private BlockEntityMachineTrackingRadar tracking() {
        return menu.blockEntity();
    }

    @Override
    protected int titleCenterX() {
        return 110;
    }

    @Override
    protected int titleColor() {
        return 0xFFFFFFFF;
    }

    private void updateScrollBounds() {
        this.scrollBounds = tracking().knownSats.size() - 7; // supports 7 lines
        if (this.scrollBounds < 0) this.scrollBounds = 0;
        if (this.scrollIndex < 0) this.setScroll(0);
        if (this.scrollIndex > scrollBounds) this.setScroll(scrollBounds);
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        updateScrollBounds();
        BlockEntityMachineTrackingRadar tracking = tracking();

        blit(graphics, 0, 0, 0, 0, imageWidth, 132, -1);
        blit(graphics, 40, 140, 40, 140, 176, 100, -1);

        if (tracking.mode == 0) {
            blit(graphics, 7, 17, 232, 155, 18, 9, -1);
            blit(graphics, 19, 56, 9, 140, 9, 24, -1);

            if (tracking.progress > 0) {
                int p = (int) Math.ceil(tracking.progress * 168);
                blit(graphics, 44, 117, 0, 240, p, 9, -1);
            }
            if (tracking.lastSecondaryTimer > 0) {
                blit(graphics, 10, 81, 0, 165, 14, 35, 0xFFFFFF00);
            }
            if (tracking.lastTertiaryTimer > 0) {
                blit(graphics, 26, 81, 16, 165, 11, 35, 0xFFFFFF00);
            }
        } else if (tracking.mode == 1) {
            blit(graphics, 7, 26, 232, 164, 18, 9, -1);
            blit(graphics, 10, 81, 0, 165, 14, 35, -1);
        } else if (tracking.mode == 2) {
            blit(graphics, 7, 35, 232, 173, 18, 9, -1);
            blit(graphics, 26, 81, 16, 165, 11, 35, -1);
        }

        // scroll
        blit(graphics, getScrollBarXPos(), getScrollBarYPos(), draggingScroll ? 244 : 232, 140, 12, 15, -1);

        // power
        int j = (int) (tracking.power * 88 / BlockEntityMachineTrackingRadar.MAX_POWER);
        blit(graphics, 232, 106 - j, 216, 228 - j, 16, j, -1);
    }

    private void blit(
            GuiGraphicsExtractor graphics, int x, int y, int u, int v, int width, int height, int color) {
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TEXTURE,
                leftPos + x,
                topPos + y,
                u,
                v,
                width,
                height,
                256,
                256,
                color);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        BlockEntityMachineTrackingRadar tracking = tracking();

        // no mode
        if (tracking.mode < 0) {
            graphics.text(font, "No mode selected", 48, 22, 0xFF00FF00, false);

        // primary
        } else if (tracking.mode == 0) {

            if (tracking.knownSats.isEmpty()) {
                graphics.text(font, "No known satellites", 48, 22, 0xFF00FF00, false);

            } else for (int k = 0; k < 7; k++) {
                int index = k + scrollIndex;
                if (index >= tracking.knownSats.size()) break;
                int[] sat = tracking.knownSats.get(index);
                String label = sat[1] + "-" + sat[2] + "-" + sat[3];
                graphics.text(font, label, 58, 22 + k * 12, 0xFF00FF00, false);

                SatelliteType type =
                        index < tracking.knownTypes.size() ? tracking.knownTypes.get(index) : null;
                if (type != null) {
                    ItemStack icon = new ItemStack(type.item());
                    graphics.pose().pushMatrix();
                    graphics.pose().scale(0.5F, 0.5F);
                    graphics.item(icon, 48 * 2, (22 + k * 12) * 2);
                    graphics.pose().popMatrix();
                }
            }
        // secondary
        } else if (tracking.mode == 1) {
            graphics.text(font, "Secondary tracking radar", 48, 22, 0xFF00FF00, false);

        // tertiary
        } else if (tracking.mode == 2) {
            graphics.text(font, "Tertiary tracking radar", 48, 22, 0xFF00FF00, false);
        }

        drawElectricityInfo(
                graphics,
                mouseX,
                mouseY,
                232,
                18,
                16,
                88,
                tracking.power,
                BlockEntityMachineTrackingRadar.MAX_POWER);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int x = (int) event.x(), y = (int) event.y();

        if (leftPos + 200 <= x && leftPos + 200 + 34 + 14 > x && topPos + 18 < y && topPos + 18 + 88 >= y) {
            draggingScroll = true;
        }

        CompoundTag data = null;

        for (int j = 0; j < 3; j++) {
            if (this.checkClick(x, y, 7, 17 + 9 * j, 18, 9)) {
                data = new CompoundTag();
                data.putByte("b", (byte) j);
                break;
            }
        }

        if (data != null) {
            playClick();
            PacketWire.sendToServer(new NbtControlPayload(tracking().getBlockPos(), data));
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingScroll) {
            updateScrollBounds();
            int range = 74; // 106 scroll bar size, -7 pixels on top and bottom
            int sY = Mth.clamp((int) event.y() - topPos - 24, 0, 92);
            double scrollFrac = (double) sY / (double) range;
            int row = (int) Math.round(scrollBounds * scrollFrac);
            this.setScroll(row);
            return true;
        }

        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingScroll = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && checkClick((int) mouseX, (int) mouseY, 0, 0, imageWidth, imageHeight)) {
            updateScrollBounds();
            int scrollDir = scrollY > 0 ? 1 : -1;
            this.setScroll(this.getScroll() - scrollDir);
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    public int getScroll() {
        return Mth.clamp(scrollIndex, 0, scrollBounds);
    }

    public void setScroll(int scroll) {
        this.scrollIndex = Mth.clamp(scroll, 0, scrollBounds);
    }

    public int getScrollBarXPos() {
        return 200;
    }

    public int getScrollBarYPos() {
        int scrollArea = 88 - 15; // bar height minus the scroll knob's height
        double scrollProgress = (double) scrollIndex / (double) (scrollBounds < 1 ? 1 : scrollBounds);
        if (scrollProgress > 1) {
            scrollProgress = 1;
            this.setScroll(scrollBounds);
        }
        int scrollYPos = 18 + (int) (scrollProgress * scrollArea);
        return scrollYPos;
    }
}
