package me.mykindos.betterpvp.buildmod;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A screen with a titled panel in the middle, in the stepped iron style of our menus. */
abstract class PanelScreen extends Screen {

    static final int PADDING = 13;
    static final int HEADER = 24;
    static final int EDGE = 0xFF0E0A08;
    static final int IRON = 0xFF6B5D51;
    static final int IRON_SHADE = 0xFF332D2B;
    static final int FILL = 0xFF171312;
    static final int GRAY = 0xFF968C88;
    static final int WHITE = 0xFFFFFFFF;
    private static final int CREAM = 0xFFFFE3B8;
    /** How far each corner steps in. */
    private static final int STEP = 4;

    private final int wantedWidth;
    private final int wantedHeight;
    int left;
    int top;
    int panelWidth;
    int panelHeight;

    PanelScreen(Component title, int width, int height) {
        super(title);
        this.wantedWidth = width;
        this.wantedHeight = height;
    }

    /** Places the panel. Call this before adding anything to it. */
    @Override
    protected void init() {
        panelWidth = Math.min(wantedWidth, width - 8);
        panelHeight = Math.min(wantedHeight, height - 8);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        stepped(graphics, 0, EDGE);
        stepped(graphics, 1, IRON);
        stepped(graphics, 2, IRON_SHADE);
        stepped(graphics, 3, EDGE);
        stepped(graphics, 4, FILL);
        final int line = top + HEADER;
        graphics.fill(left + 4, line, left + panelWidth - 4, line + 1, EDGE);
        graphics.fill(left + 3, line + 1, left + panelWidth - 3, line + 2, IRON);
        graphics.fill(left + 3, line + 2, left + panelWidth - 3, line + 3, IRON_SHADE);
        graphics.fill(left + 4, line + 3, left + panelWidth - 4, line + 4, EDGE);
        // Capitals are 7 high
        graphics.centeredText(font, title, width / 2, top + 4 + (HEADER - 4 - 7) / 2, CREAM);
    }

    /** The panel's shape, {@code inset} pixels smaller on every side. */
    private void stepped(GuiGraphicsExtractor graphics, int inset, int color) {
        graphics.fill(left + STEP + inset, top + inset, left + panelWidth - STEP - inset, top + panelHeight - inset, color);
        graphics.fill(left + inset, top + STEP + inset, left + panelWidth - inset, top + panelHeight - STEP - inset, color);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
