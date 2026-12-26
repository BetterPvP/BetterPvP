package me.mykindos.betterpvp.buildmod;

import java.util.function.Consumer;
import me.mykindos.betterpvp.buildmod.protocol.BuildPage;
import me.mykindos.betterpvp.buildmod.protocol.EnterBuild;
import me.mykindos.betterpvp.buildmod.protocol.FindBuilds;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Every build, with a search, to go to one or to pick one. The server sends the list in pages, as far as the player scrolls. */
final class BuildsScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 6;
    private static final int SEARCH = 125;
    private static final int MOST_BUILDS = 10_000;

    private final @Nullable Screen parent;
    private final Consumer<String> picked;
    /** The build or uploaded world the player is in. */
    private @Nullable String here;
    private final BuildAlbum album;
    private EditBox search;
    private BuildGrid grid;

    private BuildsScreen(String title, BuildAlbum album, @Nullable Screen parent, Consumer<String> picked) {
        super(Component.translatable(title), 448, 352);
        this.album = album;
        this.parent = parent;
        this.picked = picked;
    }

    /** Goes to the build that is picked, and has a button to make a new one. */
    static BuildsScreen toEnter(BuildAlbum album) {
        return new BuildsScreen("betterpvp-build.builds.title", album, null,
                build -> ClientPlayNetworking.send(BuildPayload.of(new EnterBuild(build))));
    }

    /** Goes back to the screen it came from. */
    static BuildsScreen toPick(BuildAlbum album, Screen parent, Consumer<String> picked) {
        return new BuildsScreen("betterpvp-build.new.pick", album, parent, picked);
    }

    @Override
    protected void init() {
        super.init();
        final int x = left + PADDING;
        final int inside = panelWidth - 2 * PADDING;
        final int first = top + HEADER + 9;
        final int last = top + panelHeight - PADDING - ROW;

        // Kept when the window changes size
        final String typed = search == null ? "" : search.getValue();
        search = new EditBox(font, x + inside - SEARCH, top + 6, SEARCH, 16, Component.translatable("betterpvp-build.builds.search"));
        search.setValue(typed);
        search.setHint(Component.translatable("betterpvp-build.builds.search").withColor(GRAY));
        grid = new BuildGrid(x, first, inside, last - first - GAP, album, this::request, this::pick);
        search.setResponder(text -> {
            grid.clear();
            request(0);
        });
        addRenderableWidget(search);
        addRenderableWidget(grid);
        final int back = parent == null ? (inside - GAP) / 2 : inside;
        if (parent == null) {
            addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.new.title"),
                    button -> minecraft.gui.setScreen(new NewBuildScreen(album, this, here, null, ""))).bounds(x, last, back, ROW).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.back"), button -> onClose())
                .bounds(x + inside - back, last, back, ROW).build());
        request(0);
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    /** A page for an earlier search comes too late to matter. */
    void show(BuildPage page) {
        if (search.getValue().equals(page.getSearch()) && isUsable(page)) {
            here = page.getHere();
            grid.show(page);
        }
    }

    /** Any server can send a page, and a broken one would crash the game. */
    private static boolean isUsable(BuildPage page) {
        return page.getOffset() >= 0 && page.getTotal() >= 0 && page.getTotal() <= MOST_BUILDS && page.getLive() >= 0 && page.getLive() <= page.getTotal()
                && page.getBuilds() != null && page.getBuilds().stream().allMatch(build ->
                        build != null && build.getName() != null && build.getPeople() != null);
    }

    private void request(int offset) {
        ClientPlayNetworking.send(BuildPayload.of(new FindBuilds(search.getValue(), offset)));
    }

    private void pick(String build) {
        // First, since the parent shows what was picked when it opens
        picked.accept(build);
        onClose();
    }

    /** Enter takes the first of those that match. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isConfirmation() && getFocused() == search && !search.getValue().isBlank() && grid.first() != null) {
            pick(grid.first().getName());
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
