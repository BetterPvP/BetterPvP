package me.mykindos.betterpvp.buildmod;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import me.mykindos.betterpvp.buildmod.protocol.Structures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** The rows of {@link StructuresScreen}, with a heading over the structures that stand in a row together. */
final class StructuresList extends IronList<StructuresList.StructureRow> {

    private static final List<String> STATES = List.of(Structures.Structure.PUBLISHED, Structures.Structure.CHANGED, Structures.Structure.NEW,
            Structures.Structure.NO_ANCHOR);

    private final Consumer<String> enter;

    StructuresList(Minecraft client, int x, int y, int width, int height, Consumer<String> enter) {
        super(client, x, y, width, height);
        this.enter = enter;
    }

    void show(List<Structures.Structure> structures) {
        final List<StructureRow> rows = new ArrayList<>();
        String heading = null;
        for (Structures.Structure structure : structures) {
            if (!structure.getRow().equals(heading)) {
                heading = structure.getRow();
                rows.add(new Heading(heading));
            }
            rows.add(new Entry(structure));
        }
        note = rows.isEmpty() ? Component.translatable("betterpvp-build.structures.none") : null;
        final double scrolled = scrollAmount();
        replaceEntries(rows);
        setScrollAmount(scrolled);
    }

    abstract class StructureRow extends IronList<StructureRow>.Row {
    }

    private final class Heading extends StructureRow {

        private final String title;

        private Heading(String title) {
            this.title = title;
        }

        @Override
        boolean isUsable() {
            return false;
        }

        @Override
        void use() {
            // There is nothing to click
        }

        @Override
        boolean isBoxed() {
            return false;
        }

        @Override
        void extractInside(GuiGraphicsExtractor graphics, int right, int textY, boolean marked, int mouseX) {
            graphics.text(minecraft.font, title, getX() + 1, textY + 2, PanelScreen.CREAM);
            graphics.fill(getX() + minecraft.font.width(title) + 6, textY + 5, right, textY + 6, PanelScreen.IRON_SHADE);
        }

        @Override
        public Component getNarration() {
            return Component.literal(title);
        }
    }

    private final class Entry extends StructureRow {

        private final Structures.Structure structure;

        private Entry(Structures.Structure structure) {
            this.structure = structure;
        }

        @Override
        boolean isUsable() {
            return true;
        }

        @Override
        void use() {
            enter.accept(structure.getId());
        }

        @Override
        void extractInside(GuiGraphicsExtractor graphics, int right, int textY, boolean marked, int mouseX) {
            graphics.text(minecraft.font, structure.getName(), getX() + 7, textY, PanelScreen.WHITE);
            // None until the server has looked. A newer server can have other ones
            if (structure.getState() != null && STATES.contains(structure.getState())) {
                final Component state = Component.translatable("betterpvp-build.structures." + structure.getState());
                graphics.text(minecraft.font, state, right - 7 - minecraft.font.width(state), textY, PlotView.isProblem(structure) ? PanelScreen.ORANGE
                        : PlotView.isToPublish(structure) ? PanelScreen.GREEN : PanelScreen.GRAY);
            }
        }

        @Override
        public Component getNarration() {
            return Component.literal(structure.getName());
        }
    }
}
