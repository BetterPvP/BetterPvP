package me.mykindos.betterpvp.buildmod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import me.mykindos.betterpvp.buildmod.MapList.Line;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.datapoint.DatapointType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Every datapoint of the build on a map, with the types beside it. What the build still needs is on top of those. */
final class DatapointsScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 6;
    private static final int SEARCH = 125;
    /** The type of what has none, which no type is called. */
    private static final String NONE = "";

    private final DatapointTools tools;
    private final MapGround ground;
    private EditBox search;
    private DatapointMap map;
    private MapList list;
    /** The type that shows alone. Null for all. */
    private @Nullable String type;
    /** What was under a click, when that was more than one. */
    private List<Datapoint> picked = List.of();
    /** Turning every prop takes a second click. */
    private boolean sure;

    DatapointsScreen(DatapointTools tools, MapGround ground) {
        super(text("datapoints.title"), 632, 352);
        this.tools = tools;
        this.ground = ground;
    }

    private static Component text(String key, Object... words) {
        return Component.translatable("betterpvp-build." + key, words);
    }

    @Override
    protected void init() {
        super.init();
        final int x = left + PADDING;
        final int start = top + HEADER + 9;
        final int high = top + panelHeight - PADDING - start;
        final int inside = panelWidth - 2 * PADDING;
        final int wide = Math.min(high, inside * 3 / 5);
        final int listX = x + wide + GAP + 3;
        // Kept when the window changes size, with what was typed
        final String typed = search == null ? "" : search.getValue();
        search = new EditBox(font, x + inside - SEARCH, top + 6, SEARCH, 16, text("builds.search"));
        search.setValue(typed);
        search.setHint(text("builds.search").copy().withColor(GRAY));
        search.setResponder(changed -> {
            picked = List.of();
            list.setScrollAmount(0);
            show();
        });
        final DatapointMap before = map;
        map = new DatapointMap(x + 1, start + 1, wide - 2, high - 2, tools.getView(), ground, this::click);
        final long props = tools.getView().props();
        final boolean turns = Datapoint.PROP.equals(type) && props > 0;
        list = new MapList(minecraft, listX, start, x + inside - listX, turns ? high - ROW - GAP : high);
        addRenderableWidget(search);
        addRenderableWidget(map);
        addRenderableWidget(list);
        if (turns) {
            addRenderableWidget(Button.builder(text(sure ? "datapoints.turn-sure" : "datapoints.turn", props), button -> {
                if (sure) {
                    tools.turnIntoModels(null);
                } else {
                    sure = true;
                    rebuildWidgets();
                }
            }).bounds(listX, start + high - ROW, x + inside - listX, ROW).build());
        }
        if (before == null) {
            ground.refresh(minecraft.level, minecraft.player.blockPosition(), minecraft.options.getEffectiveRenderDistance());
            map.fit(all());
        } else {
            map.copy(before);
        }
        show();
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    @Override
    public void removed() {
        DatapointMap.close();
    }

    private List<Datapoint> all() {
        return tools.getView().byDistance(minecraft.player.position()).stream().map(Map.Entry::getKey).toList();
    }

    private static String typeOf(DatapointView view, Datapoint datapoint) {
        return view.typeOf(datapoint) == null ? NONE : datapoint.getType();
    }

    private void show() {
        final DatapointView view = tools.getView();
        final List<Map.Entry<Datapoint, Double>> found = view.byDistance(minecraft.player.position()).stream().filter(entry -> type == null || type.equals(typeOf(view, entry.getKey())))
                .filter(entry -> DatapointPicks.matches(view.nameOf(entry.getKey()) + " " + String.join(" ", entry.getKey().getProperties().values()), search.getValue().strip())).toList();
        map.show(found.stream().map(Map.Entry::getKey).toList());
        final List<Line> lines = new ArrayList<>();
        if (!picked.isEmpty() || !search.getValue().isBlank()) {
            found.stream().filter(entry -> picked.isEmpty() || picked.contains(entry.getKey())).map(entry -> line(entry.getKey(), entry.getValue())).forEach(lines::add);
            list.note = lines.isEmpty() ? text("pick.none") : null;
            if (!picked.isEmpty()) {
                lines.addFirst(new Line(ItemStack.EMPTY, text("back").getString(), "", null, null, () -> {
                    picked = List.of();
                    show();
                }, null, false));
            }
        } else {
            list.note = null;
            view.missing().forEach(missing -> lines.add(new Line(TypeGrid.iconOf(missing), missing.getName(), "", text("datapoints.place"), null, () -> tools.placeNext(missing), null, false)));
            addTypes(lines);
        }
        list.show(lines);
    }

    private void addTypes(List<Line> lines) {
        final DatapointView view = tools.getView();
        final List<Datapoint> all = all();
        lines.add(typeLine(null, ItemStack.EMPTY, text("datapoints.all").getString(), all.size()));
        final Map<String, Long> counts = all.stream().collect(Collectors.groupingBy(datapoint -> typeOf(view, datapoint), Collectors.counting()));
        final Long untyped = counts.remove(NONE);
        counts.entrySet().stream().map(entry -> {
            final DatapointType counted = view.typeOf(entry.getKey());
            return typeLine(entry.getKey(), TypeGrid.iconOf(counted), counted.getName(), entry.getValue());
        }).sorted(Comparator.comparing(Line::getName, String.CASE_INSENSITIVE_ORDER)).forEach(lines::add);
        if (untyped != null) {
            lines.add(typeLine(NONE, ItemStack.EMPTY, text("datapoint.no-type").getString(), untyped));
        }
    }

    private Line typeLine(@Nullable String id, ItemStack icon, String name, long count) {
        final boolean chosen = id == null ? type == null : id.equals(type);
        return new Line(icon, name, String.valueOf(count), null, null, () -> {
            type = chosen ? null : id;
            sure = false;
            rebuildWidgets();
        }, id, chosen);
    }

    private Line line(Datapoint datapoint, double distance) {
        final DatapointType shown = tools.getView().typeOf(datapoint);
        return new Line(shown == null ? ItemStack.EMPTY : TypeGrid.iconOf(shown), tools.getView().nameOf(datapoint), text("datapoints.away", Math.round(distance)).getString(),
                text("datapoints.edit"), () -> tools.edit(datapoint), () -> tools.goTo(datapoint), null, false);
    }

    private void click(List<Datapoint> found, boolean right) {
        if (found.size() > 1) {
            picked = found;
            list.setScrollAmount(0);
            show();
        } else if (right) {
            tools.edit(found.getFirst());
        } else {
            tools.goTo(found.getFirst());
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        final String hovered = list.hoveredType();
        map.lit = hovered == null ? datapoint -> true : datapoint -> hovered.equals(typeOf(tools.getView(), datapoint));
        super.extractBackground(graphics, mouseX, mouseY, delta);
    }
}
