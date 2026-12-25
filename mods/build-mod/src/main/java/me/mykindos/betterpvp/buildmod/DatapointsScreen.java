package me.mykindos.betterpvp.buildmod;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import me.mykindos.betterpvp.buildmod.PickList.Line;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Every datapoint of the build, by type, to go to one. What the build still needs is on top. */
final class DatapointsScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 6;
    /** The key of the group on top, which no type is called. */
    static final String NEEDED = "";

    private final DatapointTools tools;
    /** The groups that are unfolded, by name. */
    private final Set<String> unfolded;
    private Tab tab = Tab.ALL;
    private EditBox search;
    private PickList list;
    /** Turning every prop takes a second click. */
    private boolean sure;

    DatapointsScreen(DatapointTools tools, Set<String> unfolded) {
        super(text("datapoints.title"), 338, 312);
        this.tools = tools;
        this.unfolded = unfolded;
    }

    private static Component text(String key, Object... words) {
        return Component.translatable("betterpvp-build." + key, words);
    }

    @Override
    protected void init() {
        super.init();
        final int x = left + PADDING;
        final int inside = panelWidth - 2 * PADDING;
        final int first = top + HEADER + 9;
        final int last = top + panelHeight - PADDING - ROW;
        int nextX = x;
        for (Tab choice : Tab.values()) {
            final Component label = text("datapoints." + choice.name().toLowerCase(Locale.ROOT));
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
        search = new EditBox(font, nextX, first, x + inside - nextX, ROW, search, text("builds.search"));
        search.setHint(text("builds.search").copy().withColor(GRAY));
        search.setResponder(typed -> {
            list.setScrollAmount(0);
            show();
        });
        list = new PickList(minecraft, x, first + ROW + GAP, inside, last - first - ROW - 2 * GAP);
        addRenderableWidget(search);
        addRenderableWidget(list);
        final long props = tools.getView().props();
        final int half = (inside - GAP) / 2;
        addRenderableWidget(Button.builder(text("back"), button -> onClose()).bounds(x, last, props == 0 ? inside : half, ROW).build());
        if (props > 0) {
            addRenderableWidget(Button.builder(text(sure ? "datapoints.turn-sure" : "datapoints.turn", props), button -> {
                if (sure) {
                    tools.turnIntoModels(null);
                } else {
                    sure = true;
                    rebuildWidgets();
                }
            }).bounds(x + half + GAP, last, inside - half - GAP, ROW).build());
        }
        show();
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    void show() {
        final DatapointView view = tools.getView();
        final List<Line> lines = new ArrayList<>();
        final List<DatapointType> missing = view.missing().stream().filter(type -> tab.shapes.stream().anyMatch(type.getShapes()::contains) && isFound(type.getName())).toList();
        addGroup(lines, NEEDED, text("datapoints.needed").getString(), missing.stream()
                .map(type -> new Line(type.getName(), type.getGroup(), text("datapoints.place"), () -> tools.placeNext(type))).toList());

        final Map<String, List<Line>> groups = view.byDistance(minecraft.player.position()).stream()
                .filter(entry -> tab.shapes.contains(entry.getKey().getShape()))
                .filter(entry -> isFound(view.nameOf(entry.getKey()) + " " + String.join(" ", entry.getKey().getProperties().values())))
                .collect(Collectors.groupingBy(entry -> groupOf(entry.getKey()), () -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER),
                        Collectors.mapping(entry -> line(entry.getKey(), entry.getValue()), Collectors.toList())));
        final String noType = text("datapoint.no-type").getString();
        final List<Line> untyped = groups.remove(noType);
        groups.forEach((name, inside) -> addGroup(lines, name, name, inside));
        if (untyped != null) {
            addGroup(lines, noType, noType, untyped);
        }
        list.note = lines.isEmpty() ? text("pick.none") : null;
        list.show(lines);
    }

    private String groupOf(Datapoint datapoint) {
        final DatapointType type = tools.getView().typeOf(datapoint);
        return type == null ? text("datapoint.no-type").getString() : type.getName();
    }

    private Line line(Datapoint datapoint, double distance) {
        return new Line(tools.getView().nameOf(datapoint), text("datapoints.away", Math.round(distance)).getString(), text("datapoints.go"),
                () -> tools.goTo(datapoint));
    }

    /** A search looks into every group. */
    private void addGroup(List<Line> lines, String key, String name, List<Line> inside) {
        if (inside.isEmpty()) {
            return;
        }
        final boolean open = unfolded.contains(key) || !search.getValue().isBlank();
        lines.add(new Line(name, open, inside.size(), () -> {
            if (!unfolded.remove(key)) {
                unfolded.add(key);
            }
            show();
        }));
        if (open) {
            lines.addAll(inside);
        }
    }

    private boolean isFound(String text) {
        return DatapointPicks.matches(text, search.getValue().strip());
    }

    private enum Tab {
        ALL(Shape.values()),
        POINTS(Shape.POINT, Shape.PERSPECTIVE),
        AREAS(Shape.BOX, Shape.POLYGON, Shape.PATH);

        private final Set<Shape> shapes;

        Tab(Shape... shapes) {
            this.shapes = Set.of(shapes);
        }
    }
}
