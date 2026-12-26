package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** What stands beside a {@link DatapointMap}: types with how many there are, or datapoints. */
final class MapList extends IronList<MapList.LineRow> {

    MapList(Minecraft client, int x, int y, int width, int height) {
        super(client, x, y, width, height);
    }

    void show(List<Line> lines) {
        final double scrolled = scrollAmount();
        replaceEntries(lines.stream().map(LineRow::new).toList());
        setScrollAmount(scrolled);
    }

    /** The type that the mouse is on. Null for none. */
    @Nullable String hoveredType() {
        return getHovered() == null ? null : getHovered().line.getType();
    }

    @Value
    static class Line {

        ItemStack icon;
        String name;
        /** On the right. */
        String detail;
        /** After the detail, for a click of its own. Null for none. */
        @Nullable Component action;
        @Nullable Runnable act;
        Runnable use;
        /** What it shows when it is a type. Null otherwise. */
        @Nullable String type;
        boolean chosen;
    }

    @RequiredArgsConstructor
    final class LineRow extends IronList<LineRow>.Row {

        private final Line line;

        @Override
        boolean isUsable() {
            return true;
        }

        @Override
        boolean isChosen() {
            return line.isChosen();
        }

        @Override
        void use() {
            line.getUse().run();
        }

        private int actionX() {
            return getX() + getWidth() - 7 - minecraft.font.width(line.getAction());
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
            if (line.getAct() != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT && event.x() >= actionX() - 4) {
                playDownSound(minecraft.getSoundManager());
                line.getAct().run();
                return true;
            }
            return super.mouseClicked(event, doubled);
        }

        @Override
        void extractInside(GuiGraphicsExtractor graphics, int right, int textY, boolean marked, int mouseX) {
            graphics.fakeItem(line.getIcon(), getX() + 3, getY() + 2);
            int end = right - 7;
            if (line.getAction() != null) {
                final boolean aimed = line.getAct() == null || marked && mouseX >= actionX() - 4;
                graphics.text(minecraft.font, line.getAction(), actionX(), textY, aimed ? PanelScreen.ORANGE : PanelScreen.GRAY);
                end = actionX() - 7;
            }
            final String name = minecraft.font.plainSubstrByWidth(line.getName(), end - getX() - 23);
            graphics.text(minecraft.font, name, getX() + 23, textY, PanelScreen.WHITE);
            // The name counts, so the rest only shows when there is room for it
            final int detailX = end - minecraft.font.width(line.getDetail());
            if (detailX >= getX() + 28 + minecraft.font.width(name)) {
                graphics.text(minecraft.font, line.getDetail(), detailX, textY, PanelScreen.GRAY);
            }
        }

        @Override
        public Component getNarration() {
            return Component.literal(line.getName());
        }
    }
}
