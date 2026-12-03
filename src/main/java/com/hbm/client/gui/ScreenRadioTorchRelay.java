// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.client.gui;

import com.hbm.blockentity.network.BlockEntityRadioTorchRelay;
import com.hbm.lib.Library;
import com.hbm.packet.PacketWire;
import com.hbm.packet.toserver.NbtControlPayload;
import net.minecraft.client.Minecraft;
import com.hbm.backport.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import com.hbm.backport.client.gui.input.KeyEvent;
import com.hbm.backport.client.gui.input.MouseButtonEvent;
import com.hbm.backport.client.rendertype.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import com.hbm.backport.client.gui.ScreenCompat;
import com.hbm.backport.client.gui.WidgetBridge;

public final class ScreenRadioTorchRelay extends ScreenCompat {

    private static final ResourceLocation TEXTURE =
            Library.id("textures/gui/machine/gui_rtty_relay.png");
    private static final int X_SIZE = 256;
    private static final int Y_SIZE = 78;
    private static final int CONCAT_X = 137;
    private static final int POLLING_X = 173;
    private static final int SAVE_X = 209;
    private static final int BUTTON_Y = 17;
    private static final int BUTTON_SIZE = 18;

    private final BlockEntityRadioTorchRelay rtty;
    private int guiLeft;
    private int guiTop;
    private EditBox frequency;
    private EditBox expression;

    public ScreenRadioTorchRelay(BlockEntityRadioTorchRelay rtty) {
        super(Component.translatable("container.rttyRelay"));
        this.rtty = rtty;
    }

    @Override
    protected void init() {
        guiLeft = (width - X_SIZE) / 2;
        guiTop = (height - Y_SIZE) / 2;

        int oX = 4;
        int oY = 4;

        frequency =
                field(
                        guiLeft + 25 + oX,
                        guiTop + 17 + oY,
                        90 - oX * 2,
                        rtty.channel == null ? "" : rtty.channel,
                        15);
        expression =
                field(
                        guiLeft + 7 + oX,
                        guiTop + 53 + oY,
                        220 - oX * 2,
                        rtty.expression == null ? "" : rtty.expression,
                        100);
    }

    private EditBox field(int x, int y, int width, String value, int maxLength) {
        EditBox field = new EditBox(font, x, y, width, 14, Component.empty());
        field.setBordered(false);
        field.setTextColor(0xFF00FF00);
        field.setTextColorUneditable(0xFF00FF00);
        field.setMaxLength(maxLength);
        field.setValue(value);
        addRenderableWidget(field);
        return field;
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TEXTURE,
                guiLeft,
                guiTop,
                0F,
                0F,
                X_SIZE,
                Y_SIZE,
                256,
                256);
        if (rtty.polling) {
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    TEXTURE,
                    guiLeft + POLLING_X,
                    guiTop + BUTTON_Y,
                    0F,
                    78F,
                    BUTTON_SIZE,
                    BUTTON_SIZE,
                    256,
                    256);
        }
        if (rtty.concat) {
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    TEXTURE,
                    guiLeft + CONCAT_X,
                    guiTop + BUTTON_Y,
                    18F,
                    78F,
                    BUTTON_SIZE,
                    BUTTON_SIZE,
                    256,
                    256);
        }
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        Component title = Component.translatable("container.rttyRelay");
        graphics.text(
                font,
                title,
                guiLeft + X_SIZE / 2 - font.width(title) / 2,
                guiTop + 6,
                0xFF404040,
                false);

        if (inButton(mouseX, mouseY, CONCAT_X)) {
            graphics.setTooltipForNextFrame(
                    font,
                    Component.literal(rtty.concat ? "Concatenate" : "Calculate"),
                    mouseX,
                    mouseY);
        } else if (inButton(mouseX, mouseY, POLLING_X)) {
            graphics.setTooltipForNextFrame(
                    font,
                    Component.literal(rtty.polling ? "Polling" : "State Change"),
                    mouseX,
                    mouseY);
        } else if (inButton(mouseX, mouseY, SAVE_X)) {
            graphics.setTooltipForNextFrame(
                    font, Component.translatable("desc.shared.saveSettings"), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();

        if (inButton(mouseX, mouseY, CONCAT_X)) {
            click();
            CompoundTag data = new CompoundTag();
            data.putBoolean("m", !rtty.concat);
            send(data);
            return true;
        }

        if (inButton(mouseX, mouseY, POLLING_X)) {
            click();
            CompoundTag data = new CompoundTag();
            data.putBoolean("p", !rtty.polling);
            send(data);
            return true;
        }

        if (inButton(mouseX, mouseY, SAVE_X)) {
            click();
            CompoundTag data = new CompoundTag();
            data.putString("c", frequency.getValue());
            data.putString("e", expression.getValue());
            send(data);
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    private static void click() {
        Minecraft.getInstance()
                .getSoundManager()
                .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
    }

    private boolean inButton(double mouseX, double mouseY, int x) {
        return guiLeft + x <= mouseX
                && guiLeft + x + BUTTON_SIZE > mouseX
                && guiTop + BUTTON_Y < mouseY
                && guiTop + BUTTON_Y + BUTTON_SIZE >= mouseY;
    }

    private void send(CompoundTag data) {
        PacketWire.sendToServer(new NbtControlPayload(rtty.getBlockPos(), data));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (minecraft != null
                && WidgetBridge.matches(minecraft.options.keyInventory, event)
                && !(getFocused() instanceof EditBox box && box.canConsumeInput())) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
