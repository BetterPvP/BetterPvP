package me.mykindos.betterpvp.buildmod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Stream;
import me.mykindos.betterpvp.buildmod.PickList.Line;
import me.mykindos.betterpvp.buildmod.protocol.Choices;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Every model in a grid, on the whole screen. The one that is picked shows beside it, with what it is placed with. */
final class ModelsScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 6;
    private static final int SEARCH = 125;
    private static final int LONGEST = 256;
    private static final int LABEL = 62;
    private static final int NARROWEST = 170;
    private static final int WIDEST = 380;
    private static final int BOX_FILL = 0xFF231C1A;
    /** How long the grid takes to make room, in milliseconds. */
    private static final float MOVING = 220;
    /** The most of that in one frame, so that it also shows on a slow computer. */
    private static final long LONGEST_FRAME = 50;
    private static final String IDLE = "idle";
    private static final List<TextColor> COLORS = List.of(TextColor.WHITE, TextColor.GRAY, TextColor.DARK_GRAY, TextColor.BLACK, TextColor.RED, TextColor.DARK_RED,
            TextColor.GOLD, TextColor.YELLOW, TextColor.GREEN, TextColor.DARK_GREEN, TextColor.AQUA, TextColor.DARK_AQUA, TextColor.BLUE, TextColor.DARK_BLUE,
            TextColor.LIGHT_PURPLE, TextColor.DARK_PURPLE);

    private final ModelScreen parent;
    private final DatapointTools tools;
    private final ModelTool models;
    private final DatapointType type;
    private Filter filter = Filter.ALL;
    private boolean paused;
    private @Nullable Choices all;
    /** The one beside the grid. */
    private @Nullable String model;
    /** Everything but the model. It stays for the next one, except for the animation. */
    private final Map<String, String> properties = new HashMap<>();
    private float turn = 30;
    private boolean turning;
    private EditBox search;
    private ModelGrid grid;
    /** What is under the preview. It only shows once there is room. */
    private final List<AbstractWidget> editor = new ArrayList<>();
    private int gridTop;
    private int previewBottom;
    /** Whether the grid makes room or takes it back, and how far that is, from 0 to 1. */
    private boolean open;
    private float moved = 1;
    private long before = Util.getMillis();
    private double seconds;
    /** Has the speed in it. */
    private double previewSeconds;
    /** The figure in the colours that are picked. */
    private @Nullable ModelFigure figure;
    private @Nullable ModelFigure uncolored;
    private @Nullable String colors;

    ModelsScreen(ModelScreen parent, DatapointTools tools, ModelTool models, DatapointType type) {
        super(Component.translatable("betterpvp-build.pick.models"), Integer.MAX_VALUE, Integer.MAX_VALUE);
        this.parent = parent;
        this.tools = tools;
        this.models = models;
        this.type = type;
        tools.getMotions().start();
    }

    private static Component text(String key) {
        return Component.translatable("betterpvp-build." + key);
    }

    @Override
    protected void init() {
        super.init();
        final int x = left + PADDING;
        final int inside = panelWidth - 2 * PADDING;
        final int first = top + HEADER + 9;
        final int bottom = top + panelHeight - PADDING;
        final String typed = search == null ? "" : search.getValue();
        search = new EditBox(font, x + inside - SEARCH, top + 6, SEARCH, 16, text("builds.search"));
        search.setMaxLength(LONGEST);
        search.setValue(typed);
        search.setHint(text("builds.search").copy().withColor(GRAY));
        search.setResponder(changed -> {
            grid.setScrollAmount(0);
            show();
        });
        addRenderableWidget(search);
        int next = x;
        for (Filter choice : Filter.values()) {
            final Component label = text(choice.label);
            final int wide = font.width(label) + 16;
            addRenderableWidget(new ChoiceButton(next, first, wide, ROW, label, choice == filter, () -> {
                filter = choice;
                grid.setScrollAmount(0);
                rebuildWidgets();
            }));
            next += wide + GAP;
        }
        final Checkbox pause = Checkbox.builder(text("models.pause"), font).selected(paused).onValueChange((box, isPaused) -> paused = isPaused).build();
        pause.setPosition(Math.max(next + GAP, x + inside - pause.getWidth()), first + (ROW - pause.getHeight()) / 2);
        addRenderableWidget(pause);
        gridTop = first + ROW + GAP;
        final double scrolled = grid == null ? 0 : grid.scrollAmount();
        moved = 1;
        grid = new ModelGrid(x, gridTop, inside, gridWidth(open), bottom - gridTop, tools.getMotions(), this::look);
        grid.setChosen(model);
        addRenderableWidget(grid);
        addEditor(x + inside - editorWidth(), bottom);
        show();
        grid.setScrollAmount(scrolled);
    }

    private int editorWidth() {
        return Math.clamp((panelWidth - 2 * PADDING) * 53 / 100, NARROWEST, WIDEST);
    }

    private int gridWidth(boolean isOpen) {
        return panelWidth - 2 * PADDING - (isOpen ? editorWidth() + 2 * GAP : 0);
    }

    private void addEditor(int x, int bottom) {
        editor.clear();
        final int wide = editorWidth();
        final int field = wide - LABEL;
        final List<AbstractWidget> rows = List.of(
                new ValueButton(field, ROW, nameOf("animation"), this::playing, () -> pickFrom("animation", this::animations)),
                new FactorSlider(field, ROW, nameOf("speed"), properties, "speed", 10),
                new FactorSlider(field, ROW, nameOf("size"), properties, "size", 16),
                new ValueButton(field, ROW, nameOf("color"), () -> properties.getOrDefault("color", text("models.plain").getString()), () -> pickFrom("color", this::colors)));
        final int last = bottom - ROW;
        previewBottom = last - rows.size() * (ROW + 4) - GAP;
        for (int row = 0; row < rows.size(); row++) {
            rows.get(row).setPosition(x + LABEL, previewBottom + GAP + row * (ROW + 4));
        }
        editor.addAll(rows);
        editor.add(Button.builder(text("models.place"), button -> place()).bounds(x, last, (wide - GAP) / 2, ROW).build());
        editor.add(Button.builder(text("models.reset"), button -> {
            properties.clear();
            rebuildWidgets();
        }).bounds(x + wide - (wide - GAP) / 2, last, (wide - GAP) / 2, ROW).build());
        editor.add(new ChoiceButton(x + wide - 18, gridTop + 4, 14, 14, Component.literal("x"), false, this::close));
        editor.forEach(this::addRenderableWidget);
    }

    private Component nameOf(String key) {
        return Component.literal(type.property(key).getName());
    }

    /** What the preview plays. */
    private String playing() {
        final List<String> known = tools.animationsOf(model);
        return properties.getOrDefault("animation", known.isEmpty() || known.contains(IDLE) ? IDLE : text("models.plain").getString());
    }

    private void pickFrom(String key, Function<String, List<String>> values) {
        minecraft.gui.setScreen(new PickScreen(this, nameOf(key), text("builds.search"), typed -> {
            final List<Line> lines = new ArrayList<>();
            if (typed.isEmpty()) {
                lines.add(new Line(text("models.plain").getString(), "", () -> set(key, null)));
            }
            values.apply(typed).forEach(value -> lines.add(new Line(value, "", () -> set(key, value))));
            return lines;
        }));
    }

    private void set(String key, @Nullable String value) {
        if (value == null) {
            properties.remove(key);
        } else {
            properties.put(key, value);
        }
        previewSeconds = 0;
        minecraft.gui.setScreen(this);
    }

    private List<String> animations(String typed) {
        return tools.animationsOf(model).stream().filter(name -> DatapointPicks.matches(name, typed)).toList();
    }

    /** Minecraft's sixteen, or what was typed. */
    private List<String> colors(String typed) {
        final List<String> names = COLORS.stream().map(TextColor::serialize).filter(name -> DatapointPicks.matches(name, typed)).toList();
        return names.isEmpty() ? List.of(typed) : names;
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    /** Lists what fits the search and the filter. */
    void show() {
        final String typed = search.getValue().strip();
        if (all == null) {
            all = tools.knownChoices(type, type.property("model"), "").orElse(null);
        }
        // With every name here, a search needs no answer from the server
        final Choices known = all == null || all.getFound() <= all.getValues().size() ? all
                : tools.knownChoices(type, type.property("model"), typed).orElse(null);
        final List<String> here = tools.getView().valuesOf(Datapoint.MODEL, "model");
        final Stream<String> found = filter == Filter.HERE ? here.stream() : known == null ? Stream.empty() : known.getValues().stream();
        // A search in all of them finds effects as well
        grid.show(found.filter(name -> DatapointPicks.matches(name, typed)).filter(name -> switch (filter) {
            case ALL -> !typed.isEmpty() || !tools.getMotions().isEffect(name);
            case HERE -> true;
            case EFFECTS -> tools.getMotions().isEffect(name);
        }).toList());
    }

    private void look(String name) {
        if (!name.equals(model)) {
            model = name;
            properties.remove("animation");
            previewSeconds = 0;
        }
        grid.setChosen(name);
        if (!open) {
            move(true);
        }
    }

    private void close() {
        move(false);
        model = null;
    }

    private void move(boolean toOpen) {
        open = toOpen;
        moved = 0;
        grid.startMoving(gridWidth(toOpen));
        if (!toOpen) {
            grid.setChosen(null);
        }
    }

    private void place() {
        final DatapointDraft draft = new DatapointDraft(Shape.PERSPECTIVE);
        draft.become(type);
        draft.getProperties().put("model", model);
        draft.getProperties().putAll(properties);
        models.choose(minecraft, draft);
    }

    /** Moves everything on by the time since the last frame. */
    private void advance() {
        final long now = Util.getMillis();
        if (!paused) {
            seconds += (now - before) / 1000.0;
            previewSeconds += (now - before) / 1000.0 * FactorSlider.factorOf(properties, "speed");
        }
        moved = Math.min(1, moved + Math.min(now - before, LONGEST_FRAME) / MOVING);
        before = now;
        grid.setSeconds(seconds);
        // Slower towards the end
        final float eased = 1 - (float) Math.pow(1 - moved, 3);
        grid.move(Math.round(gridWidth(!open) + (gridWidth(open) - gridWidth(!open)) * eased), eased);
        editor.forEach(widget -> widget.visible = open && moved == 1);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        advance();
        super.extractBackground(graphics, mouseX, mouseY, delta);
        final int right = left + panelWidth - PADDING;
        final int start = grid.getRight() + 2 * GAP;
        if (model == null || start >= right) {
            return;
        }
        graphics.fill(start, gridTop, right, previewBottom, EDGE);
        graphics.fill(start + 1, gridTop + 1, right - 1, previewBottom - 1, BOX_FILL);
        extractPreview(graphics, start + 1, right - 1);
        if (editor.getFirst().visible) {
            for (int row = 0; row < 4; row++) {
                // Capitals are 7 high
                graphics.text(font, editor.get(row) instanceof FactorSlider slider ? slider.getName() : editor.get(row).getMessage(), start, editor.get(row).getY() + (ROW - 7) / 2, WHITE);
            }
        }
    }

    private void extractPreview(GuiGraphicsExtractor graphics, int start, int end) {
        final ModelFigure found = tools.getMotions().find(model, properties.get("animation"));
        final String wanted = properties.get("color");
        if (found != uncolored || !Objects.equals(wanted, colors)) {
            uncolored = found;
            colors = wanted;
            figure = found == null || wanted == null ? found : found.colored(wanted);
        }
        if (figure != null && !figure.isEmpty()) {
            FigureState.draw(graphics, figure, previewSeconds, turn, true, start, gridTop + 1, end, previewBottom - 1);
            final Vector3f[] around = figure.around(new Quaternionf());
            final Vector3f size = new Vector3f(around[1]).sub(around[0]).mul((float) FactorSlider.factorOf(properties, "size"));
            graphics.text(font, String.format(Locale.ROOT, "%.1f x %.1f x %.1f", size.x, size.y, size.z), start + 6, previewBottom - 14, GRAY);
        }
        graphics.text(font, font.plainSubstrByWidth(model, end - start - 32), start + 6, gridTop + 7, CREAM);
    }

    private boolean isOverPreview(double x, double y) {
        return open && x > grid.getRight() + 2 * GAP && x < left + panelWidth - PADDING && y > gridTop && y < previewBottom;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        turning = isOverPreview(event.x(), event.y());
        return super.mouseClicked(event, doubled) || turning;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double x, double y) {
        if (!turning) {
            return super.mouseDragged(event, x, y);
        }
        turn += (float) x;
        return true;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private enum Filter {

        ALL("datapoints.all"), HERE("pick.used"), EFFECTS("models.effects");

        private final String label;

        Filter(String label) {
            this.label = label;
        }
    }
}
