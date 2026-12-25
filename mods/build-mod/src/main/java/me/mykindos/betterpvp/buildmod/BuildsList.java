package me.mykindos.betterpvp.buildmod;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import me.mykindos.betterpvp.buildmod.protocol.BuildPage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The rows of {@link BuildsScreen}. There is a row for every build at once, and a page is asked for once one of its rows shows. */
final class BuildsList extends IronList<BuildsList.BuildRow> {

    private final IntConsumer request;
    private final Consumer<String> enter;
    private final ItemStack world = new ItemStack(Items.GRASS_BLOCK);
    private final ItemStack structures = new ItemStack(Items.BRICKS);
    /** The offsets asked for so far. */
    private final Set<Integer> asked = new HashSet<>();
    private int pageSize;

    BuildsList(Minecraft client, int x, int y, int width, int height, IntConsumer request, Consumer<String> enter) {
        super(client, x, y, width, height);
        this.request = request;
        this.enter = enter;
    }

    void clear() {
        clearEntries();
        asked.clear();
        note = null;
        setScrollAmount(0);
    }

    void show(BuildPage page) {
        if (page.getOffset() == 0) {
            asked.clear();
            pageSize = page.getBuilds().size();
            note = page.getTotal() == 0 ? Component.translatable("betterpvp-build.builds.none") : null;
            final List<BuildRow> rows = new ArrayList<>();
            for (int index = 0; index < page.getTotal(); index++) {
                rows.add(new BuildRow(index));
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

    final class BuildRow extends IronList<BuildRow>.Row {

        private final int index;
        private BuildPage.Build build;

        private BuildRow(int index) {
            this.index = index;
        }

        @Override
        boolean isUsable() {
            return build != null;
        }

        @Override
        void use() {
            enter.accept(build.getName());
        }

        @Override
        void extractInside(GuiGraphicsExtractor graphics, int right, int textY, boolean marked, int mouseX) {
            if (build == null) {
                requestPageOf(index);
                return;
            }
            graphics.fakeItem(build.isStructures() ? structures : world, getX() + 3, getY() + 2);
            graphics.text(minecraft.font, build.getName(), getX() + 24, textY, PanelScreen.WHITE);
            final Component state = Component.translatable("betterpvp-build.builds."
                    + (build.isLive() ? "live" : build.isPublished() ? "published" : "not-published"));
            final int stateX = right - 7 - minecraft.font.width(state);
            graphics.text(minecraft.font, state, stateX, textY, build.isLive() ? PanelScreen.GREEN : PanelScreen.GRAY);
            final int peopleX = getX() + 24 + minecraft.font.width(build.getName()) + 7;
            graphics.text(minecraft.font, minecraft.font.plainSubstrByWidth(String.join(", ", build.getPeople()), stateX - 7 - peopleX),
                    peopleX, textY, PanelScreen.GRAY);
        }

        @Override
        public Component getNarration() {
            return build == null ? CommonComponents.EMPTY : Component.literal(build.getName());
        }
    }
}
