package me.mykindos.betterpvp.buildmod;

import java.util.Locale;
import java.util.function.Predicate;
import me.mykindos.betterpvp.buildmod.protocol.EnterStructure;
import me.mykindos.betterpvp.buildmod.protocol.FindStructures;
import me.mykindos.betterpvp.buildmod.protocol.PublishStructures;
import me.mykindos.betterpvp.buildmod.protocol.Structures;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Every structure of the world the player is in, to go to one or to publish what changed. */
final class StructuresScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 6;

    private final PlotView plots;
    private Tab tab = Tab.ALL;
    private EditBox search;
    private StructuresList list;
    private Button publish;

    StructuresScreen(PlotView plots) {
        super(Component.literal(plots.get().getBuild()), 338, 312);
        this.plots = plots;
    }

    @Override
    public void added() {
        super.added();
        // The states are as old as the last look
        ClientPlayNetworking.send(BuildPayload.of(new FindStructures()));
    }

    @Override
    protected void init() {
        super.init();
        final int x = left + PADDING;
        final int inside = panelWidth - 2 * PADDING;
        final int first = top + HEADER + 9;
        final int last = top + panelHeight - PADDING - ROW;
        final int actions = last - GAP - ROW;

        int nextX = x;
        for (Tab choice : Tab.values()) {
            final Component label = Component.translatable("betterpvp-build.structures." + choice.name().toLowerCase(Locale.ROOT));
            final int wide = font.width(label) + 16;
            addRenderableWidget(new ChoiceButton(nextX, first, wide, ROW, label, choice == tab, () -> {
                tab = choice;
                rebuildWidgets();
                // Ready to type
                setFocused(search);
            }));
            nextX += wide + 4;
        }
        // Kept when the window changes size, with what was typed
        search = new EditBox(font, nextX, first, x + inside - nextX, ROW, search, Component.translatable("betterpvp-build.builds.search"));
        search.setHint(Component.translatable("betterpvp-build.builds.search").withColor(GRAY));
        search.setResponder(text -> {
            list.setScrollAmount(0);
            show();
        });
        list = new StructuresList(minecraft, x, first + ROW + GAP, inside, actions - first - ROW - 2 * GAP, this::enter);
        addRenderableWidget(search);
        addRenderableWidget(list);

        final boolean canPublish = plots.get().isCanPublish();
        final int wide = (inside - (canPublish ? 2 : 1) * GAP) / (canPublish ? 3 : 2);
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.plot.title"),
                button -> minecraft.gui.setScreen(new NewPlotScreen(this, plots.get().getGroups()))).bounds(x, actions, wide, ROW).build());
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.resize"),
                button -> plots.here(minecraft).ifPresent(here -> minecraft.gui.setScreen(new ResizeScreen(plots, here))))
                .bounds(x + wide + GAP, actions, wide, ROW).build()).active = plots.here(minecraft).isPresent();
        publish = Button.builder(Component.empty(), button -> publish()).bounds(x + inside - wide, actions, wide, ROW).build();
        if (canPublish) {
            addRenderableWidget(publish);
        }
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.back"), button -> onClose()).bounds(x, last, inside, ROW).build());
        show();
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    /** Shows the structures as the server last sent them. */
    void show() {
        final String wanted = search.getValue().toLowerCase(Locale.ROOT);
        list.show(plots.get().getStructures().stream().filter(tab.shown)
                .filter(structure -> structure.getName().toLowerCase(Locale.ROOT).contains(wanted)).toList());
        final long changed = plots.get().getStructures().stream().filter(PlotView::isToPublish).count();
        publish.setMessage(Component.translatable("betterpvp-build.structures.publish", changed));
        publish.active = changed > 0;
    }

    private void enter(String structure) {
        onClose();
        ClientPlayNetworking.send(BuildPayload.of(new EnterStructure(structure)));
    }

    private void publish() {
        final long changed = plots.get().getStructures().stream().filter(PlotView::isToPublish).count();
        PublishScreen.confirm(this, Component.translatable("betterpvp-build.structures.sure", changed), Component.translatable("betterpvp-build.publish.seen"), new PublishStructures());
    }

    private enum Tab {
        ALL(structure -> true),
        CHANGES(PlotView::isToPublish),
        PROBLEMS(PlotView::isProblem);

        private final Predicate<Structures.Structure> shown;

        Tab(Predicate<Structures.Structure> shown) {
            this.shown = shown;
        }
    }
}
