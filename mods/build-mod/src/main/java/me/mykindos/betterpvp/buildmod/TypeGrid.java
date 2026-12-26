package me.mykindos.betterpvp.buildmod;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.Getter;
import lombok.Value;
import me.mykindos.betterpvp.datapoint.DatapointType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Types of datapoints with their icons, in as many columns as fit. A group stays in one column. */
final class TypeGrid extends AbstractScrollArea {

    private static final int ROW = 20;
    private static final int HEADING = 14;
    private static final int NARROWEST = 138;
    private static final int GAP = 10;
    private static final int MARKED_FILL = 0xFF4A1A0C;

    /** The types that the build can't do without and doesn't have. */
    private final List<DatapointType> missing;
    private final Consumer<DatapointType> pick;
    @Getter
    private final List<Cell> cells = new ArrayList<>();
    private final List<Cell> headings = new ArrayList<>();
    private int columnWidth;
    private int used;
    /** The one that Enter picks. */
    private @Nullable DatapointType first;

    TypeGrid(int x, int y, int width, int height, List<DatapointType> missing, Consumer<DatapointType> pick) {
        super(x, y, width, height, Component.translatable("betterpvp-build.pick.type"), defaultSettings(ROW));
        this.missing = missing;
        this.pick = pick;
    }

    /** Empty for a type without one, or with one that this version of the game doesn't have. */
    static ItemStack iconOf(DatapointType type) {
        return Optional.ofNullable(type.getIcon()).map(Identifier::tryParse).flatMap(BuiltInRegistries.ITEM::getOptional).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    void show(List<DatapointType> types, @Nullable DatapointType first) {
        this.first = first;
        cells.clear();
        headings.clear();
        final int inside = width - scrollbarWidth() - 4;
        final int[] bottoms = new int[Math.max(1, (inside + GAP) / (NARROWEST + GAP))];
        columnWidth = (inside + GAP) / bottoms.length - GAP;
        final Map<String, List<DatapointType>> groups = types.stream().collect(Collectors.groupingBy(DatapointType::getGroup, LinkedHashMap::new, Collectors.toList()));
        groups.forEach((group, members) -> {
            final int column = IntStream.range(0, bottoms.length).reduce((one, other) -> bottoms[other] < bottoms[one] ? other : one).orElseThrow();
            final int x = column * (columnWidth + GAP);
            headings.add(new Cell(group, null, ItemStack.EMPTY, x, bottoms[column]));
            bottoms[column] += HEADING;
            for (DatapointType type : members) {
                cells.add(new Cell(type.getName(), type, iconOf(type), x, bottoms[column]));
                bottoms[column] += ROW;
            }
            bottoms[column] += GAP;
        });
        used = IntStream.of(bottoms).max().orElseThrow();
        refreshScrollAmount();
    }

    @Override
    protected int contentHeight() {
        return used;
    }

    private Optional<Cell> cellAt(double mouseX, double mouseY) {
        final double x = mouseX - getX();
        final double y = mouseY - getY() + scrollAmount();
        return isMouseOver(mouseX, mouseY) ? cells.stream().filter(cell -> x >= cell.x && x < cell.x + columnWidth && y >= cell.y && y < cell.y + ROW).findAny() : Optional.empty();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (updateScrolling(event)) {
            return true;
        }
        final Optional<Cell> cell = isValidClickButton(event.buttonInfo()) ? cellAt(event.x(), event.y()) : Optional.empty();
        cell.ifPresent(clicked -> {
            playDownSound(Minecraft.getInstance().getSoundManager());
            pick.accept(clicked.type);
        });
        return cell.isPresent();
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        final Font font = Minecraft.getInstance().font;
        final int top = getY() - (int) scrollAmount();
        final Cell hovered = cellAt(mouseX, mouseY).orElse(null);
        if (cells.isEmpty()) {
            graphics.centeredText(font, Component.translatable("betterpvp-build.pick.none"), getX() + width / 2, getY() + height / 2 - 4, PanelScreen.GRAY);
        }
        graphics.enableScissor(getX(), getY(), getRight(), getBottom());
        for (Cell heading : headings) {
            IronList.heading(graphics, heading.name, getX() + heading.x, getX() + heading.x + columnWidth, top + heading.y);
        }
        for (Cell cell : cells) {
            final int x = getX() + cell.x;
            final int y = top + cell.y;
            // There can be a thousand
            if (y + ROW < getY() || y > getBottom()) {
                continue;
            }
            if (cell == hovered || cell.type == first) {
                graphics.fill(x, y, x + columnWidth, y + ROW - 1, MARKED_FILL);
            }
            graphics.fakeItem(cell.icon, x + 2, y + 1);
            graphics.text(font, font.plainSubstrByWidth(cell.name, columnWidth - 26), x + 23, y + 6, missing.contains(cell.type) ? PanelScreen.ORANGE : PanelScreen.WHITE);
        }
        graphics.disableScissor();
        extractScrollbar(graphics, mouseX, mouseY);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, createNarrationMessage());
    }

    /** A type, or the name of a group. */
    @Value
    static class Cell {

        String name;
        /** Null for a group. */
        @Nullable DatapointType type;
        ItemStack icon;
        int x;
        int y;
    }
}
