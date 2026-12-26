package me.mykindos.betterpvp.buildmod;

import java.util.List;
import java.util.function.Consumer;
import lombok.Getter;
import lombok.Setter;
import lombok.Value;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/** Models that move, in square cells. When the width changes, every cell slides to its new place. */
final class ModelGrid extends AbstractScrollArea {

    private static final int GAP = 4;
    private static final int SMALLEST = 40;
    private static final int LARGEST = 96;
    /** About how many are beside each other while the grid has the whole screen. */
    private static final int ACROSS = 10;
    private static final float TURN = 30;
    private static final int CELL_FILL = 0xFF231C1A;
    private static final int HOVER_FILL = 0xFF4A1A0C;
    private static final int CHOSEN_FILL = 0xFF7A3212;

    private final ModelMotions motions;
    private final Consumer<String> pick;
    private final int wanted;
    private Layout from;
    private Layout to;
    /** How far the cells are on their way, from 0 to 1. */
    private float moved = 1;
    private double startScroll;
    @Getter
    private List<String> models = List.of();
    @Setter
    private @Nullable String chosen;
    /** The one that the arrow keys came to. -1 for none. */
    private int selected = -1;
    /** The seconds that the animations have played. */
    @Setter
    private double seconds;

    ModelGrid(int x, int y, int fullWidth, int width, int height, ModelMotions motions, Consumer<String> pick) {
        super(x, y, width, height, Component.translatable("betterpvp-build.pick.models"), defaultSettings(20));
        this.motions = motions;
        this.pick = pick;
        this.wanted = Math.clamp(fullWidth / ACROSS, SMALLEST, LARGEST);
        this.to = layoutOf(width);
        this.from = to;
    }

    private Layout layoutOf(int width) {
        final int inside = width - scrollbarWidth() - 4;
        final int columns = Math.max(1, (inside + GAP) / (wanted + GAP));
        return new Layout(columns, (inside + GAP) / (float) columns);
    }

    void show(List<String> models) {
        this.models = models;
        selected = Math.min(selected, models.size() - 1);
        refreshScrollAmount();
    }

    /** Gets ready for another width. The chosen one stays as high on the screen as it can. */
    void startMoving(int newWidth) {
        final int index = models.indexOf(chosen);
        from = to;
        to = layoutOf(newWidth);
        startScroll = scrollAmount();
        moved = 0;
        if (index >= 0) {
            setScrollAmount(to.y(index) - from.y(index) + startScroll);
        } else {
            refreshScrollAmount();
        }
    }

    void move(int width, float moved) {
        setWidth(width);
        this.moved = moved;
    }

    @Override
    protected int contentHeight() {
        return models.isEmpty() ? 0 : (int) to.y(models.size() - 1) + to.side();
    }

    private int side() {
        return Math.round(Mth.lerp(moved, from.side(), to.side()));
    }

    int screenX(int index) {
        return getX() + Math.round(Mth.lerp(moved, from.x(index), to.x(index)));
    }

    int screenY(int index) {
        return getY() + (int) Math.round(Mth.lerp(moved, from.y(index) - startScroll, to.y(index) - scrollAmount()));
    }

    private int indexAt(double mouseX, double mouseY) {
        if (isMouseOver(mouseX, mouseY)) {
            for (int index = 0; index < models.size(); index++) {
                if (mouseX >= screenX(index) && mouseX < screenX(index) + side() && mouseY >= screenY(index) && mouseY < screenY(index) + side()) {
                    return index;
                }
            }
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (updateScrolling(event)) {
            return true;
        }
        final int index = isValidClickButton(event.buttonInfo()) ? indexAt(event.x(), event.y()) : -1;
        if (index >= 0) {
            pick(index);
        }
        return index >= 0;
    }

    private void pick(int index) {
        playDownSound(Minecraft.getInstance().getSoundManager());
        selected = index;
        pick.accept(models.get(index));
    }

    /** The arrow keys go from model to model, and Enter picks one. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isSelection() && selected >= 0) {
            pick(selected);
            return true;
        }
        final int step = event.isRight() ? 1 : event.isLeft() ? -1 : event.isDown() ? to.columns : event.isUp() ? -to.columns : 0;
        final int next = selected < 0 ? 0 : selected + step;
        if (step == 0 || next < 0 || next >= models.size()) {
            return false;
        }
        selected = next;
        setScrollAmount(Math.clamp(scrollAmount(), Math.max(0, to.y(next) + to.side() - height), to.y(next)));
        return true;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        final Font font = Minecraft.getInstance().font;
        if (models.isEmpty()) {
            graphics.centeredText(font, Component.translatable("betterpvp-build.pick.none"), getX() + width / 2, getY() + height / 2 - 4, PanelScreen.GRAY);
        }
        final int hovered = indexAt(mouseX, mouseY);
        final int side = side();
        graphics.enableScissor(getX(), getY(), getRight(), getBottom());
        for (int index = 0; index < models.size(); index++) {
            final int x = screenX(index);
            final int y = screenY(index);
            if (y + side <= getY() || y >= getBottom()) {
                continue;
            }
            final String model = models.get(index);
            final boolean isChosen = model.equals(chosen);
            final boolean marked = index == hovered || isFocused() && index == selected;
            graphics.fill(x, y, x + side, y + side, isChosen || marked ? PanelScreen.ORANGE : PanelScreen.EDGE);
            graphics.fill(x + 1, y + 1, x + side - 1, y + side - 1, isChosen ? CHOSEN_FILL : marked ? HOVER_FILL : CELL_FILL);
            final ModelFigure figure = motions.find(model, null);
            if (figure != null && !figure.isEmpty()) {
                FigureState.draw(graphics, figure, seconds, TURN, false, x + 1, y + 1, x + side - 1, y + side - 1);
            } else if (figure != null) {
                // Without a look in the resource pack, its name is all there is
                graphics.centeredText(font, font.plainSubstrByWidth(model, side - 6), x + side / 2, y + side / 2 - 4, PanelScreen.GRAY);
            }
        }
        graphics.disableScissor();
        extractScrollbar(graphics, mouseX, mouseY);
        if (hovered >= 0) {
            graphics.setTooltipForNextFrame(font, Component.literal(models.get(hovered)), mouseX, mouseY);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, selected < 0 ? createNarrationMessage() : Component.literal(models.get(selected)));
    }

    /** Where the cells are in a grid of some width, from the top of the first one. */
    @Value
    private static class Layout {

        int columns;
        /** From one cell to the next. */
        float step;

        private float x(int index) {
            return index % columns * step;
        }

        private float y(int index) {
            return index / columns * step;
        }

        private int side() {
            return (int) step - GAP;
        }
    }
}
