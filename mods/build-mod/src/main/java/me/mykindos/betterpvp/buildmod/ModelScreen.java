package me.mykindos.betterpvp.buildmod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import me.mykindos.betterpvp.buildmod.protocol.AimModel;
import me.mykindos.betterpvp.buildmod.protocol.Choices;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import net.minecraft.client.Camera;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Goes through the models. The one that is picked stands beside the panel, where the server shows it to this player alone. */
public final class ModelScreen extends PanelScreen {

    private static final int MARGIN = 8;
    private static final int ROW = 20;
    private static final int GAP = 6;
    private static final int HEADING = 14;
    private static final int LONGEST = 256;
    /** What a model does when it isn't told to do anything else. */
    private static final String IDLE = "idle";
    /** How many blocks away it stands when there is room for that. */
    private static final double FAR = 4;
    private static final double NEAR = 0.5;
    /** How much of the space beside the panel it takes. */
    private static final double FILLED = 0.8;

    private final DatapointTools tools;
    private final ModelTool models;
    private final DatapointType type;
    /** What an empty search finds. Null until the server has answered. */
    private @Nullable Choices all;
    private @Nullable String model;
    private @Nullable String animation;
    /** Holds the size, once it is another than 1. It shows as text, since the model fills the window at any size. */
    private final Map<String, String> size = new HashMap<>();
    /** A little to the side, which shows more of it than its front alone. */
    private float turn = 30;
    /** Whether the drag began beside the panel. One that began on a scrollbar often ends up there. */
    private boolean turning;
    private EditBox search;
    private PickList list;
    private PickList animations;
    private Button place;

    ModelScreen(DatapointTools tools, ModelTool models, DatapointType type, @Nullable String model) {
        super(Component.translatable("betterpvp-build.pick.model"), 212, 400);
        this.tools = tools;
        this.models = models;
        this.type = type;
        this.model = model;
    }

    @Override
    protected void init() {
        super.init();
        left = MARGIN;
        final int x = left + PADDING;
        final int inside = panelWidth - 2 * PADDING;
        final int first = top + HEADER + 9;
        final int last = top + panelHeight - PADDING - ROW;
        final String typed = search == null ? "" : search.getValue();
        final Component hint = Component.translatable("betterpvp-build.builds.search");
        search = new EditBox(font, x, first, inside, ROW, hint);
        search.setMaxLength(LONGEST);
        search.setValue(typed);
        search.setHint(hint.copy().withColor(GRAY));
        search.setResponder(text -> {
            list.setScrollAmount(0);
            show();
        });
        final int third = (inside - 2 * GAP) / 3;
        final int listed = first + ROW + GAP;
        // A third of what is left, in whole rows
        final int moving = Math.max(1, (last - listed) / 3 / IronList.ROW) * IronList.ROW + IronList.MARGIN;
        final int movingTop = last - GAP - moving;
        list = new PickList(minecraft, x, listed, inside, movingTop - HEADING - GAP - listed);
        list.browsed = this::look;
        animations = new PickList(minecraft, x, movingTop, inside, moving);
        place = Button.builder(Component.translatable("betterpvp-build.models.place"), button -> take()).bounds(x, last, third, ROW).build();
        addRenderableWidget(search);
        addRenderableWidget(list);
        addRenderableWidget(animations);
        addRenderableWidget(place);
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.models.browse"), button -> minecraft.gui.setScreen(new ModelsScreen(this, tools, models, type)))
                .bounds(x + third + GAP, last, inside - 2 * (third + GAP), ROW).build());
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.cancel"), button -> onClose())
                .bounds(x + inside - third, last, third, ROW).build());
        show();
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    /** Lists the models, with those that stand nearby first, and the animations of the one that shows. */
    void show() {
        final String typed = search.getValue().strip();
        if (all == null) {
            all = tools.knownChoices(type, type.property("model"), "").orElse(null);
        }
        // With every name here, a search needs no answer from the server
        final Choices found = all == null || all.getFound() <= all.getValues().size() ? all
                : tools.knownChoices(type, type.property("model"), typed).orElse(null);
        if (found != null) {
            list(found, typed);
        }
        showAnimations();
    }

    private void list(Choices found, String typed) {
        final List<String> near = tools.getView().valuesOf(Datapoint.MODEL, "model").stream().filter(name -> DatapointPicks.matches(name, typed)).toList();
        final List<String> others = found.getValues().stream().filter(name -> DatapointPicks.matches(name, typed) && !near.contains(name)).toList();
        final List<String> names = new ArrayList<>(near);
        names.addAll(others);
        final List<PickList.Line> lines = new ArrayList<>();
        add(lines, "pick.used", near);
        add(lines, "pick.models", others);
        if (all.getFound() == 0 && names.isEmpty() && !typed.isEmpty()) {
            // The server takes any name while it can't read the asset store
            names.add(typed);
            lines.add(line(typed));
        }
        if (!names.contains(model)) {
            model = names.isEmpty() ? null : names.getFirst();
            animation = null;
            size.clear();
        }
        if (found.getFound() > found.getValues().size()) {
            lines.add(new PickList.Line(Component.translatable("betterpvp-build.pick.first", found.getValues().size(), found.getFound()).getString(), "", null));
        }
        list.note = names.isEmpty() ? Component.translatable("betterpvp-build.pick.none") : null;
        list.show(lines, model);
    }

    private void add(List<PickList.Line> lines, String heading, List<String> names) {
        if (!names.isEmpty()) {
            lines.add(PickList.Line.heading(heading));
            names.stream().map(this::line).forEach(lines::add);
        }
    }

    /** The first click shows it, and the second takes it. */
    private PickList.Line line(String name) {
        return new PickList.Line(name, "", () -> {
            if (name.equals(model)) {
                take();
            } else {
                look(name);
            }
        });
    }

    private void look(String name) {
        model = name;
        animation = null;
        size.clear();
        list.choose(name);
        animations.setScrollAmount(0);
        showAnimations();
    }

    private void showAnimations() {
        place.active = model != null;
        final List<String> known = model == null ? List.of() : tools.animationsOf(model);
        final String playing = animation == null ? IDLE : animation;
        animations.note = known.isEmpty() && model != null && tools.knowsAnimationsOf(model) ? Component.translatable("betterpvp-build.models.still") : null;
        animations.show(known.stream().map(name -> new PickList.Line(name, "", () -> {
            // Once more stops it
            animation = name.equals(animation) ? null : name;
            showAnimations();
        })).toList(), playing);
    }

    private DatapointDraft draft() {
        final DatapointDraft draft = new DatapointDraft(Shape.PERSPECTIVE);
        draft.become(type);
        draft.getProperties().put("model", model);
        draft.getProperties().putAll(size);
        if (animation != null) {
            draft.getProperties().put("animation", animation);
        }
        return draft;
    }

    private void take() {
        models.choose(minecraft, draft());
    }

    /** Beside the panel in front of whoever looks, and closer when there are blocks in between. */
    AimModel preview() {
        if (model == null) {
            return new AimModel(null, 0);
        }
        final Camera camera = minecraft.gameRenderer.mainCamera();
        // For every block away: how many fit in half of the window, up and to the side
        final double up = Math.tan(Math.toRadians(camera.getFov()) / 2);
        final double side = up * width / height;
        final double free = 1 - (double) (left + panelWidth) / width;
        // Its front is nearer than its middle, which makes it look larger
        final double half = Math.min(up, side * free) * FILLED;
        final double room = 2 * half / (1 + half);
        final Vec3 above = new Vec3(camera.upVector()).scale(room / 2);
        final Vec3 ahead = new Vec3(camera.forwardVector()).add(new Vec3(camera.leftVector()).scale(-side * (1 - free)));
        final double away = Stream.of(ahead, ahead.add(above), ahead.subtract(above)).mapToDouble(way -> clear(camera, way, 1 + room / 2)).min().orElseThrow();
        final Vec3 at = camera.position().add(ahead.scale(away));
        final DatapointDraft draft = draft();
        draft.place(List.of(new Datapoint.Position(at.x, at.y, at.z)), ModelTool.wrap(camera.yRot() + 180 + turn), 0);
        return new AimModel(draft.toMessage(), room * away);
    }

    /** How far it can stand that way without being in a block, with its own depth behind it. */
    private double clear(Camera camera, Vec3 way, double depth) {
        final Vec3 from = camera.position();
        final HitResult hit = minecraft.level.clip(new ClipContext(from, from.add(way.scale(FAR * depth)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, minecraft.player));
        return hit.getType() == HitResult.Type.MISS ? FAR : Math.max(NEAR, hit.getLocation().distanceTo(from) / way.length() / depth);
    }

    private boolean isBeside(double x) {
        return x >= left + panelWidth;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!isBeside(x)) {
            return super.mouseScrolled(x, y, horizontal, vertical);
        }
        ModelTool.resize(size, (int) Math.signum(vertical));
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        turning = isBeside(event.x());
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double x, double y) {
        if (!turning) {
            return super.mouseDragged(event, x, y);
        }
        turn -= (float) x;
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        IronList.heading(graphics, Component.translatable("betterpvp-build.models.animations").getString(), left + PADDING, left + panelWidth - PADDING, animations.getY() - HEADING + 2);
        if (model != null) {
            graphics.centeredText(font, Component.translatable("betterpvp-build.models.turn"), (left + panelWidth + width) / 2, top + PADDING, WHITE);
            graphics.centeredText(font, "x" + ModelTool.sizeText(size), (left + panelWidth + width) / 2, top + PADDING + 14, CREAM);
        }
    }

    @Override
    boolean showsWorld() {
        return true;
    }

    @Override
    public void removed() {
        models.looked = model;
        super.removed();
    }
}
