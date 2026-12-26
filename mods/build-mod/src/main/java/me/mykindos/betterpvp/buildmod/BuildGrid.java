package me.mykindos.betterpvp.buildmod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import me.mykindos.betterpvp.buildmod.protocol.BuildPage;
import me.mykindos.betterpvp.buildmod.protocol.BuildPicture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/** The builds of {@link BuildsScreen} with their pictures. There is a cell for every build at once, and a page is asked for once one of its cells shows. */
final class BuildGrid extends AbstractScrollArea {

    private static final int NARROWEST = 92;
    private static final int GAP = 6;
    private static final int HEADING = 14;
    /** Under the picture, for the name. */
    private static final int NAME = 16;
    private static final int NAME_FILL = 0xFF231C1A;
    private static final int EMPTY_FILL = 0xFF332D2B;
    private static final int HOVER_FILL = 0xFF4A1A0C;
    private static final int PERSON_FILL = 0xC0171312;

    private final BuildAlbum album;
    private final IntConsumer request;
    private final Consumer<String> enter;
    private final ItemStack world = new ItemStack(Items.GRASS_BLOCK);
    private final ItemStack structures = new ItemStack(Items.BRICKS);
    private final int columns;
    private final int cellWidth;
    private final int cellHeight;
    /** Null for one that the server hasn't sent yet. */
    private List<BuildPage.@Nullable Build> builds = new ArrayList<>();
    /** How many are live. Those are the first. */
    private int live;
    /** The pages asked for so far. */
    private final Set<Integer> asked = new HashSet<>();
    private int pageSize;
    /** The one that the arrow keys came to. -1 for none. */
    private int selected = -1;
    private int order;
    /** Whether the server has answered. */
    private boolean known;

    BuildGrid(int x, int y, int width, int height, BuildAlbum album, IntConsumer request, Consumer<String> enter) {
        super(x, y, width, height, Component.translatable("betterpvp-build.builds.title"), defaultSettings(20));
        this.album = album;
        this.request = request;
        this.enter = enter;
        final int inside = width - scrollbarWidth() - 4;
        this.columns = Math.max(1, (inside + GAP) / (NARROWEST + GAP));
        this.cellWidth = (inside + GAP) / columns - GAP;
        this.cellHeight = (cellWidth - 2) * BuildPicture.HEIGHT / BuildPicture.WIDTH + 2 + NAME;
    }

    void clear() {
        builds.clear();
        asked.clear();
        live = 0;
        selected = -1;
        known = false;
        setScrollAmount(0);
    }

    void show(BuildPage page) {
        if (page.getOffset() == 0) {
            asked.clear();
            pageSize = page.getBuilds().size();
            known = true;
            live = page.getLive();
            order = page.getOrder();
            selected = Math.min(selected, page.getTotal() - 1);
            builds = new ArrayList<>(Collections.nCopies(page.getTotal(), null));
            refreshScrollAmount();
        } else if (page.getOrder() != order || page.getTotal() != builds.size()) {
            // Another build was opened or made meanwhile, which moves the ones after it
            request.accept(0);
            return;
        }
        for (int index = 0; index < page.getBuilds().size() && page.getOffset() + index < builds.size(); index++) {
            builds.set(page.getOffset() + index, page.getBuilds().get(index));
        }
    }

    /** Null while the server hasn't sent it. */
    BuildPage.@Nullable Build first() {
        return builds.isEmpty() ? null : builds.getFirst();
    }

    private void requestPageOf(int index) {
        if (pageSize > 0 && asked.add(index / pageSize)) {
            request.accept(index / pageSize * pageSize);
        }
    }

    private int rows(int count) {
        return (count + columns - 1) / columns;
    }

    /** Where the ones that aren't live begin. */
    private int othersY() {
        return live == 0 ? 0 : HEADING + rows(live) * (cellHeight + GAP) + GAP / 2;
    }

    /** From the top of the first one. */
    private int cellY(int index) {
        return index < live ? HEADING + index / columns * (cellHeight + GAP) : othersY() + (live == 0 ? 0 : HEADING) + (index - live) / columns * (cellHeight + GAP);
    }

    int screenX(int index) {
        return getX() + (index < live ? index : index - live) % columns * (cellWidth + GAP);
    }

    int screenY(int index) {
        return getY() + cellY(index) - (int) scrollAmount();
    }

    @Override
    protected int contentHeight() {
        return builds.isEmpty() ? 0 : cellY(builds.size() - 1) + cellHeight;
    }

    private boolean isOver(int index, double mouseX, double mouseY) {
        return isMouseOver(mouseX, mouseY) && mouseX >= screenX(index) && mouseX < screenX(index) + cellWidth && mouseY >= screenY(index) && mouseY < screenY(index) + cellHeight;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (updateScrolling(event)) {
            return true;
        }
        if (isValidClickButton(event.buttonInfo())) {
            for (int index = 0; index < builds.size(); index++) {
                if (builds.get(index) != null && isOver(index, event.x(), event.y())) {
                    playDownSound(Minecraft.getInstance().getSoundManager());
                    enter.accept(builds.get(index).getName());
                    return true;
                }
            }
        }
        return false;
    }

    /** The arrow keys go from build to build, and Enter picks one. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isSelection() && selected >= 0 && builds.get(selected) != null) {
            playDownSound(Minecraft.getInstance().getSoundManager());
            enter.accept(builds.get(selected).getName());
            return true;
        }
        final int next = selected < 0 ? 0 : event.isRight() ? selected + 1 : event.isLeft() ? selected - 1 : event.isDown() ? below(selected) : event.isUp() ? above(selected) : selected;
        if (!event.isRight() && !event.isLeft() && !event.isDown() && !event.isUp() || next < 0 || next >= builds.size()) {
            return false;
        }
        selected = next;
        setScrollAmount(Math.clamp(scrollAmount(), Math.max(0, cellY(next) + cellHeight - height), Math.max(0, cellY(next) - HEADING)));
        return true;
    }

    /** In the same column, or the last one of a shorter row. */
    private int below(int index) {
        final int last = index < live ? live - 1 : builds.size() - 1;
        if (index + columns <= last) {
            return index + columns;
        }
        final int first = index < live ? 0 : live;
        final boolean lastRow = (index - first) / columns == (last - first) / columns;
        return !lastRow ? last : index < live ? Math.min(builds.size() - 1, live + index % columns) : builds.size();
    }

    private int above(int index) {
        if (index < live || index - live >= columns) {
            return index - columns;
        }
        return live == 0 ? -1 : Math.min(live - 1, (rows(live) - 1) * columns + index - live);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        final Font font = Minecraft.getInstance().font;
        if (known && builds.isEmpty()) {
            graphics.centeredText(font, Component.translatable("betterpvp-build.builds.none"), getX() + width / 2, getY() + height / 2 - 4, PanelScreen.GRAY);
        }
        graphics.enableScissor(getX(), getY(), getRight(), getBottom());
        if (live > 0) {
            final int right = getX() + columns * (cellWidth + GAP) - GAP;
            final int top = getY() - (int) scrollAmount();
            IronList.heading(graphics, Component.translatable("betterpvp-build.builds.live").getString(), getX(), right, top + 2);
            if (builds.size() > live) {
                IronList.heading(graphics, Component.translatable("betterpvp-build.builds.other").getString(), getX(), right, top + othersY() + 2);
            }
        }
        for (int index = 0; index < builds.size(); index++) {
            if (screenY(index) + cellHeight < getY() || screenY(index) > getBottom()) {
                continue;
            }
            if (builds.get(index) == null) {
                requestPageOf(index);
            } else {
                extractCell(graphics, font, builds.get(index), screenX(index), screenY(index), isOver(index, mouseX, mouseY) || isFocused() && index == selected);
            }
        }
        graphics.disableScissor();
        extractScrollbar(graphics, mouseX, mouseY);
    }

    private void extractCell(GuiGraphicsExtractor graphics, Font font, BuildPage.Build build, int x, int y, boolean hovered) {
        final int right = x + cellWidth;
        final int bottom = y + cellHeight;
        final int pictureBottom = bottom - NAME;
        graphics.fill(x, y, right, bottom, hovered ? PanelScreen.ORANGE : PanelScreen.EDGE);
        graphics.fill(x + 1, y + 1, right - 1, bottom - 1, hovered ? HOVER_FILL : NAME_FILL);
        final Identifier picture = album.find(build);
        if (picture != null) {
            graphics.blit(picture, x + 1, y + 1, right - 1, pictureBottom - 1, 0, 1, 0, 1);
        } else {
            graphics.fill(x + 1, y + 1, right - 1, pictureBottom - 1, EMPTY_FILL);
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + cellWidth / 2F, (y + pictureBottom) / 2F);
            graphics.pose().scale(2);
            graphics.fakeItem(build.isStructures() ? structures : world, -8, -8);
            graphics.pose().popMatrix();
        }
        extractPeople(graphics, font, build.getPeople(), x + 3, y + 4, right - 4);
        // Capitals are 7 high
        graphics.text(font, font.plainSubstrByWidth(build.getName(), cellWidth - 8), x + 5, pictureBottom + (NAME - 1 - 7) / 2, PanelScreen.WHITE);
    }

    /** From the right. The ones without room are a number. */
    private static void extractPeople(GuiGraphicsExtractor graphics, Font font, List<String> people, int left, int y, int right) {
        int end = right;
        for (int index = 0; index < people.size(); index++) {
            final int others = people.size() - index - 1;
            final int room = end - left - 5 - (others == 0 ? 0 : font.width("+" + others) + 7);
            final boolean fits = index == 0 || font.width(people.get(index)) <= room;
            final String text = fits ? font.plainSubstrByWidth(people.get(index), room) : "+" + (others + 1);
            final int start = end - font.width(text) - 5;
            graphics.fill(start, y, end, y + 11, PERSON_FILL);
            graphics.text(font, text, start + 3, y + 2, PanelScreen.WHITE);
            if (!fits) {
                return;
            }
            end = start - 2;
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, selected < 0 || builds.get(selected) == null ? createNarrationMessage() : Component.literal(builds.get(selected).getName()));
    }
}
