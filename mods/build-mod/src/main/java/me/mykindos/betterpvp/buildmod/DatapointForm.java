package me.mykindos.betterpvp.buildmod;

import java.util.List;
import lombok.RequiredArgsConstructor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;

/** The fields of a {@link DatapointScreen}, each with its name before it. */
final class DatapointForm extends ContainerObjectSelectionList<DatapointForm.Row> {

    static final int FIELD = 200;
    private static final int GAP = 4;
    private static final int SCROLLBAR = 6;

    DatapointForm(Minecraft client, int x, int y, int width, int height) {
        super(client, width, height, y, IronList.ROW);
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
        // The panel is the background
    }

    @Override
    protected void extractListSeparators(GuiGraphicsExtractor graphics) {
        // The panel frames the list already
    }

    /** A row without widgets is a heading. */
    @RequiredArgsConstructor
    static final class Row extends ContainerObjectSelectionList.Entry<Row> {

        private final Component label;
        private final int color;
        /** From left to right, against the right edge. */
        private final List<AbstractWidget> widgets;

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta) {
            final int right = getX() + getWidth();
            if (widgets.isEmpty()) {
                IronList.heading(graphics, label.getString(), getX(), right, getY() + 9);
                return;
            }
            graphics.text(Minecraft.getInstance().font, label, getX() + 4, getY() + 7, color);
            int x = right;
            for (AbstractWidget widget : widgets.reversed()) {
                x -= widget.getWidth();
                widget.setPosition(x, getY());
                widget.extractRenderState(graphics, mouseX, mouseY, delta);
                x -= GAP;
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return widgets;
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return widgets;
        }
    }
}
