package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** A list inside a {@link PanelScreen}. */
abstract class IronList<R extends IronList<R>.Row> extends ObjectSelectionList<R> {

    static final int ROW = 24;
    /** Above the first row and under the last. */
    static final int MARGIN = 4;
    private static final int SCROLLBAR = 6;
    private static final int ROW_FILL = 0xFF231C1A;
    private static final int HOVER_FILL = 0xFF4A1A0C;
    private static final int CHOSEN_FILL = 0xFF7A3212;
    private static final int HOVER_EDGE = 0xFFBE652C;

    /** Shown in the middle. Null when there are rows, or while the server hasn't answered. */
    @Nullable Component note;

    IronList(Minecraft client, int x, int y, int width, int height) {
        super(client, width, height, y, ROW);
        setX(x);
    }

    @Override
    public int getRowWidth() {
        return width - SCROLLBAR - 4;
    }

    @Override
    public int getRowLeft() {
        return getX();
    }

    @Override
    protected int scrollBarX() {
        return getRight() - SCROLLBAR;
    }

    @Override
    protected void extractListBackground(GuiGraphicsExtractor graphics) {
        if (note != null) {
            graphics.centeredText(minecraft.font, note, getX() + width / 2, getY() + height / 2 - 4, PanelScreen.GRAY);
        }
    }

    @Override
    protected void extractListSeparators(GuiGraphicsExtractor graphics) {
        // The panel frames the list already
    }

    /** The rows draw their own. */
    @Override
    protected void extractSelection(GuiGraphicsExtractor graphics, R row, int color) {
    }

    static void heading(GuiGraphicsExtractor graphics, String title, int x, int right, int y) {
        final Font font = Minecraft.getInstance().font;
        graphics.text(font, title, x + 1, y, PanelScreen.CREAM);
        graphics.fill(x + font.width(title) + 6, y + 3, right, y + 4, PanelScreen.IRON_SHADE);
    }

    /** A row that does something when it is clicked or entered, if it can right now. */
    abstract class Row extends ObjectSelectionList.Entry<R> {

        abstract boolean isUsable();

        abstract void use();

        /** Whether it stays lit, since it is what was picked. */
        boolean isChosen() {
            return false;
        }

        /** A heading has no box around it. */
        boolean isBoxed() {
            return true;
        }

        /** What is in the row. */
        abstract void extractInside(GuiGraphicsExtractor graphics, int right, int textY, boolean marked, int mouseX);

        @Override
        public final void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta) {
            final boolean marked = isUsable() && (isChosen() || hovered || IronList.this.isFocused() && getSelected() == this);
            final int right = getX() + getWidth();
            final int bottom = getY() + ROW - 3;
            if (isBoxed()) {
                graphics.fill(getX(), getY(), right, bottom, isChosen() ? PanelScreen.ORANGE : marked ? HOVER_EDGE : PanelScreen.EDGE);
                graphics.fill(getX() + 1, getY() + 1, right - 1, bottom - 1, isChosen() ? CHOSEN_FILL : marked ? HOVER_FILL : ROW_FILL);
            }
            // Capitals are 7 high
            extractInside(graphics, right, getY() + (ROW - 3 - 7) / 2, marked, mouseX);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
            return event.button() == InputConstants.MOUSE_BUTTON_LEFT && tryToUse();
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            return event.isSelection() && tryToUse();
        }

        private boolean tryToUse() {
            if (isUsable()) {
                playDownSound(minecraft.getSoundManager());
                use();
                return true;
            }
            return false;
        }
    }
}
