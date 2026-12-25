package me.mykindos.betterpvp.buildmod;

import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** What can be picked in a {@link PickScreen}. */
final class PickList extends IronList<PickList.LineRow> {

    PickList(Minecraft client, int x, int y, int width, int height) {
        super(client, x, y, width, height);
    }

    void show(List<Line> lines) {
        replaceEntries(lines.stream().map(LineRow::new).toList());
    }

    @Value
    static class Line {

        String name;
        /** Shown behind it. */
        String detail;
        /** Null for a heading. */
        @Nullable Runnable pick;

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
            graphics.text(minecraft.font, line.getName(), getX() + 7, textY, PanelScreen.WHITE);
            // The name counts, so the rest makes room for it
            final int room = right - getX() - 24 - minecraft.font.width(line.getName());
            final String detail = minecraft.font.plainSubstrByWidth(line.getDetail(), Math.max(0, room));
            graphics.text(minecraft.font, detail, right - 7 - minecraft.font.width(detail), textY, PanelScreen.GRAY);
        }

        @Override
        public Component getNarration() {
            return Component.literal(line.getName());
        }
    }
}
