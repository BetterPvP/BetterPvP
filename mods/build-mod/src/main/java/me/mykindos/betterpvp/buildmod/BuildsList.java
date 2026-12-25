package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import me.mykindos.betterpvp.buildmod.protocol.BuildPage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The rows of {@link BuildsScreen}. There is a row for every build at once, and a page is asked for once one of its rows shows. */
final class BuildsList extends ObjectSelectionList<BuildsList.Row> {

    private static final int ROW = 24;
    private static final int SCROLLBAR = 6;
    private static final int ROW_FILL = 0xFF231C1A;
    private static final int HOVER_FILL = 0xFF4A1A0C;
    private static final int HOVER_EDGE = 0xFFBE652C;

    private final IntConsumer request;
    private final Consumer<String> enter;
    private final ItemStack icon = new ItemStack(Items.GRASS_BLOCK);
    /** The offsets asked for so far. */
    private final Set<Integer> asked = new HashSet<>();
    private int pageSize;
    private boolean empty;

    BuildsList(Minecraft client, int x, int y, int width, int height, IntConsumer request, Consumer<String> enter) {
        super(client, width, height, y, ROW);
        setX(x);
        this.request = request;
        this.enter = enter;
    }

    void clear() {
        clearEntries();
        asked.clear();
        empty = false;
        setScrollAmount(0);
    }

    void show(BuildPage page) {
        if (page.getOffset() == 0) {
            asked.clear();
            pageSize = page.getBuilds().size();
            empty = page.getTotal() == 0;
            final List<Row> rows = new ArrayList<>();
            for (int index = 0; index < page.getTotal(); index++) {
                rows.add(new Row(index));
            }
            final double scrolled = scrollAmount();
            replaceEntries(rows);
            setScrollAmount(scrolled);
        } else if (page.getTotal() != children().size()) {
            // The builds changed meanwhile, which moves the ones after it
            request.accept(0);
            return;
        }
        for (int index = 0; index < page.getBuilds().size() && page.getOffset() + index < children().size(); index++) {
            children().get(page.getOffset() + index).build = page.getBuilds().get(index);
        }
    }

    private void requestPageOf(int index) {
        if (pageSize > 0 && asked.add(index / pageSize)) {
            request.accept(index / pageSize * pageSize);
        }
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
        if (empty) {
            graphics.centeredText(minecraft.font, Component.translatable("betterpvp-build.builds.none"),
                    getX() + width / 2, getY() + height / 2 - 4, PanelScreen.GRAY);
        }
    }

    @Override
    protected void extractListSeparators(GuiGraphicsExtractor graphics) {
        // The panel frames the list already
    }

    /** The rows draw their own. */
    @Override
    protected void extractSelection(GuiGraphicsExtractor graphics, Row row, int color) {
    }

    final class Row extends ObjectSelectionList.Entry<Row> {

        private final int index;
        private BuildPage.Build build;

        private Row(int index) {
            this.index = index;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta) {
            final boolean marked = hovered || BuildsList.this.isFocused() && getSelected() == this;
            final int right = getX() + getWidth();
            final int bottom = getY() + ROW - 3;
            graphics.fill(getX(), getY(), right, bottom, marked ? HOVER_EDGE : PanelScreen.EDGE);
            graphics.fill(getX() + 1, getY() + 1, right - 1, bottom - 1, marked ? HOVER_FILL : ROW_FILL);
            if (build == null) {
                requestPageOf(index);
                return;
            }
            graphics.fakeItem(icon, getX() + 3, getY() + 2);
            final int textY = getY() + (ROW - 3 - 7) / 2;
            graphics.text(minecraft.font, build.getName(), getX() + 24, textY, PanelScreen.WHITE);
            final int peopleX = getX() + 24 + minecraft.font.width(build.getName()) + 7;
            graphics.text(minecraft.font, minecraft.font.plainSubstrByWidth(String.join(", ", build.getPeople()), right - 5 - peopleX),
                    peopleX, textY, PanelScreen.GRAY);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
            return event.button() == InputConstants.MOUSE_BUTTON_LEFT && enter();
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            return event.isSelection() && enter();
        }

        private boolean enter() {
            if (build != null) {
                playDownSound(minecraft.getSoundManager());
                enter.accept(build.getName());
            }
            return build != null;
        }

        @Override
        public Component getNarration() {
            return build == null ? CommonComponents.EMPTY : Component.literal(build.getName());
        }
    }
}
