// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.client.gui;

import com.hbm.backport.ItemStackTemplate;
import com.hbm.client.qmaw.QMAWClient;
import com.hbm.client.qmaw.ScreenQMAW;
import com.hbm.qmaw.QMAWCatalog;
import com.hbm.qmaw.QuickManualAndWiki;
import com.hbm.util.Calculator;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import com.hbm.backport.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import com.hbm.backport.client.gui.input.CharacterEvent;
import com.hbm.backport.client.gui.input.KeyEvent;
import com.hbm.backport.client.gui.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;
import com.hbm.backport.client.gui.ScreenCompat;

/** Calculator (hotkey N) that doubles as a QMAW browser, switched with Tab. */
public final class ScreenCalculator extends ScreenCompat {

    private static final int WIDTH = 220;
    private static final int HEIGHT = 50;
    private static final int BORDER = 2;
    private static final int MAX_HISTORY = 6;
    private static final int BORDER_COLOR = 0xFF2D2D2D, FILL_COLOR = 0xFF3D3D3D, SELECT_COLOR = 0xFF111111;
    private static final int QMAW_ENTRY_Y_SPACING = 7;
    private static final List<Result> CALC_HISTORY = new ArrayList<>(MAX_HISTORY);
    private static final List<ResourceLocation> QMAW_HISTORY = new ArrayList<>(MAX_HISTORY);
    // Can in theory add more modes if we make it an enum and use a switch, but I imagine that'd be impractical
    private static boolean qmawMode = false;

    private final List<ResourceLocation> qmawResults = new ArrayList<>();
    private QMAWCatalog catalog = QMAWCatalog.EMPTY;
    private EditBox input;
    private int selectedHist = -1;
    private String latestResult = "?";
    private String lastInput = "";

    public ScreenCalculator() {
        super(Component.translatable("hbm.key.calculator"));
    }

    @Override
    protected void init() {
        int x = startX();
        int y = startY();
        input = new EditBox(font, x + 5, y + 14, 210, 13, Component.empty());
        input.setTextColor(0xFFFFFFFF);
        input.setCanLoseFocus(false);
        input.setMaxLength(1_000);
        addRenderableWidget(input);
        setFocused(input);
        refresh();
    }

    /** @return The GUI x-coord starting position */
    private int startX() {
        return (width - WIDTH) / 2;
    }

    /** @return The GUI y-coord starting position */
    private int startY() {
        return (height - (HEIGHT + (font.lineHeight + 4) * MAX_HISTORY)) / 2;
    }

    private boolean isInputEmpty() {
        return input.getValue().isEmpty();
    }

    private String language() {
        return Minecraft.getInstance().getLanguageManager().getSelected();
    }

    private String title(QuickManualAndWiki page) {
        return ScreenQMAW.localized(page.title(), language());
    }

    // ---- input ---------------------------------------------------------------------------------

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_TAB) {
            qmawMode = !qmawMode;
            selectedHist = -1;
            refresh();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (qmawMode) executeQMAW(isInputEmpty());
            else enterCalculator();
            return true;
        }
        if (key == GLFW.GLFW_KEY_UP) {
            up();
            refresh();
            return true;
        }
        if (key == GLFW.GLFW_KEY_DOWN) {
            down();
            refresh();
            return true;
        }
        if (key == GLFW.GLFW_KEY_DELETE
                && (qmawMode ? isInputEmpty() : filteredInput().isEmpty())) {
            selectedHistSanityCheck();
            if (selectedHist >= 0) (qmawMode ? QMAW_HISTORY : CALC_HISTORY).remove(selectedHist);
            selectedHist = -1;
            refresh();
            return true;
        }
        boolean handled = super.keyPressed(event);
        if (handled) {
            selectedHist = -1;
            refresh();
        }
        return handled;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        boolean handled = super.charTyped(event);
        if (handled) {
            selectedHist = -1;
            refresh();
        }
        return handled;
    }

    /** up arrow, wraps */
    private void up() {
        int size =
                qmawMode
                        ? isInputEmpty()
                                ? QMAW_HISTORY.size()
                                : Math.min(qmawResults.size(), MAX_HISTORY)
                        : Math.min(CALC_HISTORY.size(), MAX_HISTORY);
        selectedHist = selectedHist < 0 ? size - 1 : Math.max(selectedHist - 1, -1);
    }

    /** down arrow, wraps */
    private void down() {
        if (qmawMode) {
            int size = isInputEmpty() ? QMAW_HISTORY.size() : qmawResults.size();
            selectedHist =
                    selectedHist >= size - 1
                            ? -1
                            : selectedHist >= MAX_HISTORY - 1 ? -1 : selectedHist + 1;
        } else {
            selectedHist =
                    selectedHist >= CALC_HISTORY.size() - 1
                            ? -1
                            : Math.min(selectedHist + 1, CALC_HISTORY.size() - 1);
        }
    }

    /** Re-evaluates the preview (calculator) or the search results (QMAW) for the current input. */
    private void refresh() {
        if (qmawMode) searchQMAW();
        else updatePreview();
    }

    // ---- calculator ----------------------------------------------------------------------------

    private String filteredInput() {
        return input.getValue().replaceAll("[^\\d+\\-*/%^!.()\\sA-Za-z]+", "");
    }

    private void enterCalculator() {
        selectedHistSanityCheck();
        if (selectedHist != -1) {
            input.setValue(CALC_HISTORY.get(selectedHist).expression());
            selectedHist = -1;
            updatePreview();
            return;
        }
        String expression = filteredInput();
        try {
            double result = Calculator.evaluateExpression(expression);
            CALC_HISTORY.addFirst(new Result(expression, result));
            if (CALC_HISTORY.size() > MAX_HISTORY) CALC_HISTORY.removeLast();
            String decimal = new BigDecimal(result, MathContext.DECIMAL64).toPlainString();
            minecraft.keyboardHandler.setClipboard(decimal);
            input.setValue(decimal);
            input.moveCursorToEnd(false);
            input.setHighlightPos(0);
        } catch (Exception ignored) {
        }
    }

    private void updatePreview() {
        String expression = filteredInput();
        if (expression.isEmpty()) {
            latestResult = "?";
            return;
        }
        try {
            latestResult = Double.toString(Calculator.evaluateExpression(expression));
        } catch (Exception e) {
            latestResult = e.toString();
        }
    }

    // ---- QMAW browser --------------------------------------------------------------------------

    private void searchQMAW() {
        QMAWCatalog current = QMAWClient.catalog();
        if (current != catalog) {
            // the manual was reloaded: drop what no longer exists and search again
            catalog = current;
            QMAW_HISTORY.removeIf(id -> catalog.page(id) == null);
            lastInput = null;
        }
        String query = input.getValue().toLowerCase(Locale.ROOT);
        // Reset with updated search parameters if new string to save on some compute
        if (!input.getValue().equalsIgnoreCase(lastInput)) {
            qmawResults.clear();
            lastInput = input.getValue();
            catalog.pages()
                    .forEach(
                            (id, page) -> {
                                if (!page.noIndex()
                                        && title(page).toLowerCase(Locale.ROOT).contains(query))
                                    qmawResults.add(id);
                            });
        }
        // Prioritize entries that start with the query
        qmawResults.sort(
                (id1, id2) -> {
                    String title1 = title(catalog.page(id1)), title2 = title(catalog.page(id2));
                    boolean starts1 = title1.toLowerCase(Locale.ROOT).startsWith(query),
                            starts2 = title2.toLowerCase(Locale.ROOT).startsWith(query);
                    return starts1 && !starts2
                            ? -1
                            : !starts1 && starts2 ? 1 : title1.compareTo(title2);
                });
    }

    private List<ResourceLocation> qmawEntries() {
        return isInputEmpty() ? QMAW_HISTORY : qmawResults;
    }

    private void executeQMAW(boolean historyMode) {
        selectedHistSanityCheck();
        if (selectedHist < 0) return;
        ResourceLocation id = (historyMode ? QMAW_HISTORY : qmawResults).get(selectedHist);
        QuickManualAndWiki page = catalog.page(id);
        if (page == null) return;
        QMAW_HISTORY.remove(id); // Remove duplicate history
        QMAW_HISTORY.addFirst(id);
        if (QMAW_HISTORY.size() > MAX_HISTORY) QMAW_HISTORY.removeLast();
        input.setValue(title(page));
        selectedHist = -1;
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        mc.setScreen(new ScreenQMAW(catalog, id));
    }

    private void selectedHistSanityCheck() {
        int size =
                qmawMode
                        ? qmawEntries().size()
                        : CALC_HISTORY.size();
        selectedHist = Math.clamp(selectedHist, -1, size - 1);
    }

    // ---- mouse ---------------------------------------------------------------------------------

    /** Is the mouse in a relevant spot to count its position and clicks? Ignore events outside of this range */
    private boolean isMouseInSegment(double mouseX, double mouseY) {
        int x = startX(), y = startY();
        return mouseX > x
                && mouseX < x + WIDTH
                && mouseY > y
                && mouseY < y + HEIGHT + (font.lineHeight + 4) * MAX_HISTORY;
    }

    /**
     * Returns what entry the mouse probably clicked on
     *
     * @return 0 - 5 if such entries do exist, -1 if the click was out of bounds or otherwise invalid
     */
    private int mouseEntrySelected(double mouseX, double mouseY) {
        int entry = -1;
        if (isMouseInSegment(mouseX, mouseY)) {
            int x = startX(), y = startY();
            for (int i = 0; i < MAX_HISTORY; i++) {
                int hy = qmawMode ? qmawEntryY(y, i) : calcEntryY(y, i);
                int top = qmawMode ? hy - QMAW_ENTRY_Y_SPACING / 2 : hy - 1;
                int bottom =
                        qmawMode ? hy + font.lineHeight + QMAW_ENTRY_Y_SPACING / 2 : hy + font.lineHeight;
                if (mouseX > x + 4 && mouseY > top && mouseX < x + 4 + WIDTH - 9 && mouseY < bottom) {
                    entry = i;
                    break;
                }
            }
        }
        if (entry >= (qmawMode ? qmawEntries().size() : CALC_HISTORY.size())) entry = -1;
        return entry;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean handled = super.mouseClicked(event, doubleClick);
        if (!isMouseInSegment(event.x(), event.y())) return handled;
        if ((selectedHist = mouseEntrySelected(event.x(), event.y())) >= 0) {
            if (qmawMode) {
                if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) executeQMAW(isInputEmpty());
                else if (event.button() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && isInputEmpty())
                    QMAW_HISTORY.remove(selectedHist);
            } else {
                if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) enterCalculator();
                else if (event.button() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE)
                    CALC_HISTORY.remove(selectedHist);
            }
            selectedHistSanityCheck();
            return true;
        }
        return handled;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        // Scrolling up behaves the same as up arrow, and vice versa
        if (vertical > 0) up();
        else if (vertical < 0) down();
        else return false;
        return true;
    }

    // ---- rendering -----------------------------------------------------------------------------

    private int calcEntryY(int y, int i) {
        return y + 50 + (font.lineHeight + 1) * i;
    }

    private int qmawEntryY(int y, int i) {
        return y + 35 + (font.lineHeight + QMAW_ENTRY_Y_SPACING) * i;
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = startX();
        int y = startY();
        int histHeight = (font.lineHeight + 4) * MAX_HISTORY;
        int histStart = y + 30 + font.lineHeight + 8;
        graphics.fill(x, y, x + WIDTH, y + HEIGHT + histHeight, BORDER_COLOR);
        graphics.fill(
                x + BORDER,
                y + BORDER,
                x + WIDTH - BORDER,
                y + HEIGHT - BORDER + histHeight,
                FILL_COLOR);
        if (!qmawMode) graphics.fill(x, histStart - 5, x + WIDTH, histStart - 3, BORDER_COLOR);
        if (selectedHist < 0) return;
        if (qmawMode) {
            int hy = qmawEntryY(y, selectedHist);
            graphics.fill(
                    x + 4,
                    hy - QMAW_ENTRY_Y_SPACING / 2,
                    x + 4 + WIDTH - 9,
                    hy + font.lineHeight + QMAW_ENTRY_Y_SPACING / 2,
                    SELECT_COLOR);
        } else {
            int hy = calcEntryY(y, selectedHist);
            graphics.fill(x + 4, hy - 1, x + 4 + WIDTH - 9, hy + font.lineHeight, SELECT_COLOR);
        }
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int x = startX();
        int y = startY();
        graphics.text(
                font,
                Component.translatable(qmawMode ? "gui.calc.qmawResult" : "gui.calc.calculatorResult"),
                x + 4,
                y + 4,
                0xFFFFFFFF,
                false);
        if (qmawMode) drawQMAW(graphics, mouseX, mouseY, x, y);
        else drawCalc(graphics, x, y);
    }

    private void drawCalc(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.text(font, "=" + latestResult, x + 5, y + 32, 0xFFFFFFFF, false);
        int i = 0;
        for (Result result : CALC_HISTORY) {
            graphics.text(
                    font,
                    result.expression() + " = " + result.value(),
                    x + 5,
                    calcEntryY(y, i),
                    0xFFFFFFFF,
                    false);
            i++;
        }
    }

    private void drawQMAW(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int x, int y) {
        int hover = mouseEntrySelected(mouseX, mouseY);
        List<ResourceLocation> entries = qmawEntries();
        for (int i = 0; i < Math.min(entries.size(), MAX_HISTORY); i++) {
            QuickManualAndWiki page = catalog.page(entries.get(i));
            if (page == null) continue; // reloaded while open, rebuilt on the next key press
            int hy = qmawEntryY(y, i);
            graphics.text(font, title(page), x + 25, hy, hover == i ? 0xFFFFFF00 : 0xFFFFFFFF, false);
            ItemStack icon = page.icon().map(ItemStackTemplate::create).orElse(null);
            if (icon != null) {
                graphics.item(icon, x + 5, hy - QMAW_ENTRY_Y_SPACING + 2);
                graphics.itemDecorations(font, icon, x + 5, hy - QMAW_ENTRY_Y_SPACING + 2);
            }
        }
    }

    private record Result(String expression, double value) {}
}
