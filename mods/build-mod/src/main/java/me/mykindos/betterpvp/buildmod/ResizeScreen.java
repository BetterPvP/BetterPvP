package me.mykindos.betterpvp.buildmod;

import java.util.Locale;
import me.mykindos.betterpvp.buildmod.protocol.ResizePlot;
import me.mykindos.betterpvp.buildmod.protocol.Structures;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Moves the sides of the plot the player is at. It stands beside the plot, which shows the side that the mouse is at. */
final class ResizeScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 4;
    private static final int BUTTON = 28;
    private static final int SIDES = HEADER + 26;

    private final PlotView plots;
    private final String structure;

    ResizeScreen(PlotView plots, Structures.Structure structure) {
        super(Component.translatable("betterpvp-build.resize.title", structure.getName()), 214, 240);
        this.plots = plots;
        this.structure = structure.getId();
    }

    @Override
    protected void init() {
        super.init();
        left = 8;
        plots.resizing = structure;
        final int right = left + panelWidth - PADDING;
        for (ResizePlot.Side side : ResizePlot.Side.values()) {
            final int y = rowOf(side);
            addRenderableWidget(move(side, -10, right - 4 * BUTTON - 3 * GAP, y));
            addRenderableWidget(move(side, -1, right - 3 * BUTTON - 2 * GAP, y));
            addRenderableWidget(move(side, 1, right - 2 * BUTTON - GAP, y));
            addRenderableWidget(move(side, 10, right - BUTTON, y));
        }
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.back"), button -> onClose())
                .bounds(left + PADDING, top + panelHeight - PADDING - ROW, panelWidth - 2 * PADDING, ROW).build());
    }

    private Button move(ResizePlot.Side side, int amount, int x, int y) {
        return Button.builder(Component.literal((amount > 0 ? "+" : "") + amount),
                button -> ClientPlayNetworking.send(BuildPayload.of(new ResizePlot(structure, side, amount)))).bounds(x, y, BUTTON, ROW).build();
    }

    private int rowOf(ResizePlot.Side side) {
        return top + SIDES + side.ordinal() * (ROW + GAP);
    }

    /** Closes when the plot is gone. */
    void show() {
        if (plots.find(structure).isEmpty()) {
            onClose();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        plots.marked = null;
        plots.find(structure).ifPresent(plot -> graphics.centeredText(font, Component.translatable("betterpvp-build.resize.size",
                plot.getMaxX() - plot.getMinX() + 1, plot.getMaxY() - plot.getMinY() + 1, plot.getMaxZ() - plot.getMinZ() + 1),
                left + panelWidth / 2, top + HEADER + 11, GRAY));
        for (ResizePlot.Side side : ResizePlot.Side.values()) {
            final int y = rowOf(side);
            final boolean marked = mouseX >= left && mouseX < left + panelWidth && mouseY >= y && mouseY < y + ROW;
            if (marked) {
                plots.marked = side;
            }
            graphics.text(font, Component.translatable("betterpvp-build.resize." + side.name().toLowerCase(Locale.ROOT)),
                    left + PADDING, y + (ROW - 7) / 2, marked ? ORANGE : WHITE);
        }
    }

    @Override
    boolean showsWorld() {
        return true;
    }

    @Override
    public void removed() {
        plots.resizing = null;
        plots.marked = null;
        super.removed();
    }
}
