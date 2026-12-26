package me.mykindos.betterpvp.buildmod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import me.mykindos.betterpvp.buildmod.MapList.Line;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.datapoint.DatapointType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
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
    /** The ids of what was under a click, when that was more than one. */
    private Set<String> picked = Set.of();
    /** Turning every prop takes a second click. */
    private boolean sure;
    private Button turn;
    /** The change of the datapoints that shows. */
    private int shown;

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
            picked = Set.of();
            list.setScrollAmount(0);
            show();
        });
        final DatapointMap before = map;
        map = new DatapointMap(x + 1, start + 1, wide - 2, high - 2, tools.getView(), ground, this::click);
        final double scrolled = list == null ? 0 : list.scrollAmount();
        list = new MapList(minecraft, listX, start, x + inside - listX, high);
        addRenderableWidget(search);
        addRenderableWidget(map);
        addRenderableWidget(list);
        turn = addRenderableWidget(Button.builder(Component.empty(), button -> {
            if (sure) {
                tools.turnIntoModels(null);
            } else {
                sure = true;
                show();
            }
        }).bounds(listX, start + high - ROW, x + inside - listX, ROW).build());
        if (before == null) {
            ground.refresh(minecraft.level, minecraft.player.blockPosition(), minecraft.options.getEffectiveRenderDistance());
            map.fit(all());
        } else {
            map.copy(before);
        }
        show();
        list.setScrollAmount(scrolled);
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    /** Others can change them meanwhile. */
    @Override
    public void tick() {
        if (shown != tools.getView().changes) {
            show();
        }
    }

    /** Typing always searches. */
    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        final boolean used = super.mouseReleased(event);
        setFocused(search);
        return used;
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
        shown = view.changes;
        final long props = view.props();
        turn.visible = Datapoint.PROP.equals(type) && props > 0;
        turn.setMessage(text(sure ? "datapoints.turn-sure" : "datapoints.turn", props));
        list.setHeight((turn.visible ? turn.getY() - GAP : turn.getBottom()) - list.getY());
        final String typed = search.getValue().strip();
        final List<Map.Entry<Datapoint, Double>> found = view.byDistance(minecraft.player.position()).stream().filter(entry -> type == null || type.equals(typeOf(view, entry.getKey())))
                .filter(entry -> DatapointPicks.matches(view.nameOf(entry.getKey()) + " " + String.join(" ", entry.getKey().getProperties().values()), typed)).toList();
        map.show(found.stream().map(Map.Entry::getKey).toList());
        final List<Line> lines = new ArrayList<>();
        if (picked.isEmpty()) {
            view.missing().stream().filter(missing -> DatapointPicks.matches(missing.getName() + " " + missing.getGroup(), typed))
                    .forEach(missing -> lines.add(new Line(TypeGrid.iconOf(missing), missing.getName(), "", text("datapoints.place"), null, () -> tools.placeNext(missing), null, false)));
        }
        if (!picked.isEmpty() || !typed.isEmpty()) {
            found.stream().filter(entry -> picked.isEmpty() || picked.contains(entry.getKey().getId())).map(entry -> line(entry.getKey(), entry.getValue())).forEach(lines::add);
            list.note = lines.isEmpty() ? text("pick.none") : null;
            if (!picked.isEmpty()) {
                lines.addFirst(new Line(ItemStack.EMPTY, text("back").getString(), "", null, null, () -> {
                    picked = Set.of();
                    show();
                }, null, false));
            }
        } else {
            list.note = null;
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
            show();
        }, id, chosen);
    }

    private Line line(Datapoint datapoint, double distance) {
        final DatapointType shown = tools.getView().typeOf(datapoint);
        return new Line(shown == null ? ItemStack.EMPTY : TypeGrid.iconOf(shown), tools.getView().nameOf(datapoint), text("datapoints.away", Math.round(distance)).getString(),
                text("datapoints.edit"), () -> tools.edit(datapoint), () -> tools.goTo(datapoint), null, false);
    }

    private void click(List<Datapoint> found, boolean right) {
        if (found.size() > 1) {
            picked = found.stream().map(Datapoint::getId).collect(Collectors.toSet());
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
