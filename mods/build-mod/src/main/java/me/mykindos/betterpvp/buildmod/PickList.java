package me.mykindos.betterpvp.buildmod;

import java.util.List;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** What can be picked in a {@link PickScreen}. */
final class PickList extends IronList<PickList.LineRow> {

    /** The name of the line that stays lit. Null for none. */
    private @Nullable String chosen;
    /** Hears the name of each line that the arrow keys come to. Null when only a click or Enter picks one. */
    @Nullable Consumer<String> browsed;

    PickList(Minecraft client, int x, int y, int width, int height) {
        super(client, x, y, width, height);
    }

    void show(List<Line> lines) {
        final double scrolled = scrollAmount();
        replaceEntries(lines.stream().map(LineRow::new).toList());
        setScrollAmount(scrolled);
    }

    /** Shows them with one lit, from which the arrow keys go on. */
    void show(List<Line> lines, @Nullable String chosen) {
        this.chosen = chosen;
        show(lines);
        children().stream().filter(LineRow::isChosen).findFirst().ifPresent(super::setSelected);
    }

    /** Lights another of those that show. */
    void choose(String name) {
        chosen = name;
    }

    @Override
    public void setSelected(@Nullable LineRow row) {
        super.setSelected(row);
        if (browsed != null && row != null && row.isUsable() && !row.isChosen()) {
            browsed.accept(row.line.getName());
        }
    }

    @Value
    static class Line {

        String name;
        /** Shown behind it. */
        String detail;
        /** What a click does, on the right. The detail is behind the name then. Null when that needs no words. */
        @Nullable Component action;
        /** Null for a heading. */
        @Nullable Runnable pick;
        boolean group;

        Line(String name, String detail, @Nullable Runnable pick) {
            this(name, detail, null, pick);
        }

        Line(String name, String detail, @Nullable Component action, @Nullable Runnable pick) {
            this.name = name;
            this.detail = detail;
            this.action = action;
            this.pick = pick;
            this.group = false;
        }

        /** One that folds what is under it. */
        Line(String name, boolean open, int size, Runnable fold) {
            this.name = (open ? "- " : "+ ") + name;
            this.detail = String.valueOf(size);
            this.action = null;
            this.pick = fold;
            this.group = true;
        }

        static Line heading(String key) {
            return new Line(Component.translatable("betterpvp-build." + key).getString(), "", null);
        }
    }

    @RequiredArgsConstructor
    final class LineRow extends IronList<LineRow>.Row {

        private final Line line;

        @Override
        boolean isUsable() {
            return line.getPick() != null;
        }

        @Override
        boolean isChosen() {
            return line.getPick() != null && line.getName().equals(chosen);
        }

        @Override
        boolean isBoxed() {
            return line.getPick() != null;
        }

        @Override
        void use() {
            line.getPick().run();
        }

        @Override
        void extractInside(GuiGraphicsExtractor graphics, int right, int textY, boolean marked, int mouseX) {
            if (line.getPick() == null) {
                heading(graphics, line.getName(), getX(), right, textY + 2);
                return;
            }
            graphics.text(minecraft.font, line.getName(), getX() + 7, textY, line.isGroup() ? PanelScreen.CREAM : PanelScreen.WHITE);
            // The name counts, so the rest makes room for it
            final int room = right - getX() - 24 - minecraft.font.width(line.getName());
            if (line.getAction() != null) {
                final int actionX = right - 7 - minecraft.font.width(line.getAction());
                graphics.text(minecraft.font, line.getAction(), actionX, textY, PanelScreen.ORANGE);
                graphics.text(minecraft.font, minecraft.font.plainSubstrByWidth(line.getDetail(), Math.max(0, room - right + actionX)),
                        getX() + 15 + minecraft.font.width(line.getName()), textY, PanelScreen.GRAY);
                return;
            }
            final String detail = minecraft.font.plainSubstrByWidth(line.getDetail(), Math.max(0, room));
            graphics.text(minecraft.font, detail, right - 7 - minecraft.font.width(detail), textY, PanelScreen.GRAY);
        }

        @Override
        public Component getNarration() {
            return Component.literal(line.getName());
        }
    }
}
