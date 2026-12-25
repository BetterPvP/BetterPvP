package me.mykindos.betterpvp.buildmod;

import me.mykindos.betterpvp.buildmod.protocol.BuildPage;
import me.mykindos.betterpvp.buildmod.protocol.EnterBuild;
import me.mykindos.betterpvp.buildmod.protocol.FindBuilds;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Every build, with a search. The server sends the list in pages, as far as the player scrolls. */
final class BuildsScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 6;
    private static final int MOST_BUILDS = 10_000;

    private EditBox search;
    private BuildsList list;

    BuildsScreen() {
        super(Component.translatable("betterpvp-build.builds.title"), 338, 312);
    }

    @Override
    protected void init() {
        super.init();
        final int x = left + PADDING;
        final int inside = panelWidth - 2 * PADDING;
        final int first = top + HEADER + 9;
        final int last = top + panelHeight - PADDING - ROW;

        // Kept when the window changes size, with what was typed
        search = new EditBox(font, x, first, inside, ROW, search, Component.translatable("betterpvp-build.builds.search"));
        search.setHint(Component.translatable("betterpvp-build.builds.search").withColor(GRAY));
        list = new BuildsList(minecraft, x, first + ROW + GAP, inside, last - first - ROW - 2 * GAP, this::request, this::enter);
        search.setResponder(text -> {
            list.clear();
            request(0);
        });
        addRenderableWidget(search);
        addRenderableWidget(list);
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.back"), button -> onClose())
                .bounds(x, last, inside, ROW).build());
        request(0);
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    /** A page for an earlier search comes too late to matter. */
    void show(BuildPage page) {
        if (search.getValue().equals(page.getSearch()) && isUsable(page)) {
            list.show(page);
        }
    }

    /** Any server can send a page, and a broken one would crash the game. */
    private static boolean isUsable(BuildPage page) {
        return page.getOffset() >= 0 && page.getTotal() >= 0 && page.getTotal() <= MOST_BUILDS
                && page.getBuilds() != null && page.getBuilds().stream().allMatch(build ->
                        build != null && build.getName() != null && build.getPeople() != null);
    }

    private void request(int offset) {
        ClientPlayNetworking.send(BuildPayload.of(new FindBuilds(search.getValue(), offset)));
    }

    /** Back to the game, where the server says how it goes. */
    private void enter(String build) {
        onClose();
        ClientPlayNetworking.send(BuildPayload.of(new EnterBuild(build)));
    }
}
