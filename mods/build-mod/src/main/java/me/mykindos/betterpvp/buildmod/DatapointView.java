package me.mykindos.betterpvp.buildmod;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.buildmod.protocol.Datapoints;
import me.mykindos.betterpvp.buildmod.protocol.StructureBlocks;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientMannequin;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The datapoints of the build the player is in, and how they look there. The interface has to show for them to do so. */
final class DatapointView {

    private static final double FURTHEST = 96;
    private static final float NAME_SCALE = 0.5F;
    private static final double PERSON_HEIGHT = 1.8;
    /** Of a model that stands in the build. No color is green, since most of the ground is. */
    private static final int MODEL = 0xFF4DEBE0;

    private final Map<String, DatapointType> types = new LinkedHashMap<>();
    private final Map<String, Placed> datapoints = new LinkedHashMap<>();
    /** The ids of the types that the build can't do without. */
    private List<String> needed = List.of();
    /** The world they are in. The player can have left it since. */
    private @Nullable ClientLevel level;
    /** The id of the one that the player aims at with the tools. */
    @Nullable String marked;
    /** What the next click would place. */
    private @Nullable Placed preview;
    /** Whether models are marked, and can be aimed at instead of datapoints. */
    boolean modelsShown;
    /** Whether the server hides models, so that nothing stands in the box of one. */
    boolean modelsHidden;
    private final StructureView structures = new StructureView();
    /** Goes up with every change, for a screen that shows them. */
    int changes;
    boolean structuresHidden;
    /** Stands in for everyone, one after the other. It isn't in the world, so nothing can touch it. */
    private @Nullable ClientMannequin figure;

    void setTypes(@Nullable List<DatapointType> sent) {
        changes++;
        types.clear();
        if (sent != null) {
            sent.stream().filter(DatapointView::isUsable).forEach(type -> types.put(type.getId(), type));
        }
    }

    void show(Minecraft client, Datapoints sent) {
        changes++;
        if (sent.isFirst() || client.level != level) {
            datapoints.clear();
            structures.clear();
            level = client.level;
        }
        needed = sent.getNeeded() == null ? List.of() : sent.getNeeded();
        if (sent.getDatapoints() != null) {
            sent.getDatapoints().forEach(this::put);
        }
    }

    void put(@Nullable Datapoint datapoint) {
        if (isUsable(datapoint)) {
            changes++;
            datapoints.put(datapoint.getId(), new Placed(datapoint));
        }
    }

    void show(StructureBlocks blocks) {
        structures.show(blocks);
    }

    void remove(@Nullable String id) {
        changes++;
        datapoints.remove(id);
    }

    void clear() {
        changes++;
        types.clear();
        datapoints.clear();
        structures.clear();
        preview = null;
        level = null;
        figure = null;
    }

    boolean isShown(Minecraft client) {
        return client.level != null && client.level == level && client.player != null && !client.gui.hud.isHidden();
    }

    /** Whether a world is the one that the datapoints are in. */
    boolean isIn(ClientLevel other) {
        return other == level;
    }

    /** Models show by themselves, so they are only marked for who works on them. */
    private Collection<Placed> near(Vec3 eye) {
        return datapoints.values().stream().filter(placed -> modelsShown || !isModel(placed))
                .filter(placed -> placed.bounds.distanceToSqr(eye) < FURTHEST * FURTHEST).toList();
    }

    /** The types that a shape can have. */
    List<DatapointType> typesFor(Shape shape) {
        return types.values().stream().filter(type -> type.getShapes().contains(shape)).toList();
    }

    @Nullable DatapointType typeOf(Datapoint datapoint) {
        return typeOf(datapoint.getType());
    }

    @Nullable DatapointType typeOf(@Nullable String id) {
        return types.get(id);
    }

    private static boolean isModel(Placed placed) {
        return Datapoint.MODEL.equals(placed.datapoint.getType());
    }

    /** Whether the server shows what it looks like. */
    private static boolean hasModel(Datapoint datapoint) {
        return !datapoint.getProperties().getOrDefault("model", "").isBlank();
    }

    /** How many props can become models. */
    long props() {
        return datapoints.values().stream().filter(placed -> placed.datapoint.canBecomeModel()).count();
    }

    /** Whether the build has one of a type. */
    boolean isUsed(DatapointType type) {
        return datapoints.values().stream().anyMatch(placed -> type.getId().equals(placed.datapoint.getType()));
    }

    /** The types that the build needs and doesn't have. */
    List<DatapointType> missing() {
        return needed.stream().map(types::get).filter(type -> type != null && !isUsed(type)).toList();
    }

    /** Every datapoint with how far it is, the nearest first. */
    List<Map.Entry<Datapoint, Double>> byDistance(Vec3 from) {
        return datapoints.values().stream().map(placed -> Map.entry(placed.datapoint, Math.sqrt(placed.bounds.distanceToSqr(from))))
                .sorted(Map.Entry.comparingByValue()).toList();
    }

    /** The ids of the datapoints of a type, which other datapoints name them by. */
    List<String> idsOf(String type) {
        return valuesOf(type, "id");
    }

    /** What the datapoints of a type have as a property. */
    List<String> valuesOf(String type, String property) {
        return datapoints.values().stream().filter(placed -> placed.datapoint.getType() != null && placed.datapoint.getType().equals(type))
                .map(placed -> placed.datapoint.getProperties().get(property)).filter(Objects::nonNull).distinct().sorted().toList();
    }

    /** What the player looks at or stands in. The smallest part counts, so that a corner of a path inside an area can be reached. */
    Optional<Datapoint> aimedAt(Minecraft client) {
        final Vec3 eye = client.player.getEyePosition();
        final HitResult hit = client.player.pick(FURTHEST, 1, false);
        // Something in a wall can be aimed at as well
        final Vec3 end = hit.getLocation().add(client.player.getLookAngle());
        return near(eye).stream().filter(placed -> isModel(placed) == modelsShown).flatMap(placed -> placed.space(isPerson(placed.datapoint)).filter(box -> box.contains(eye) || box.clip(eye, end).isPresent())
                        .map(box -> Map.entry(placed.datapoint, box.getSize())))
                .min(Map.Entry.comparingByValue()).map(Map.Entry::getKey);
    }

    /** What is drawn in a tick shows until the next one. */
    void tick(Minecraft client) {
        if (isShown(client)) {
            near(client.player.getEyePosition()).forEach(this::draw);
        }
    }

    /** Draws one that isn't placed yet. Null for none. */
    void preview(@Nullable Datapoint datapoint) {
        preview = datapoint == null ? null : new Placed(datapoint);
        if (preview != null) {
            draw(preview);
        }
    }

    int colorOf(Datapoint datapoint) {
        if (datapoint.getId() == null || datapoint.getId().equals(marked)) {
            return PanelScreen.WHITE;
        }
        if (Datapoint.MODEL.equals(datapoint.getType())) {
            return MODEL;
        }
        return types.containsKey(datapoint.getType()) ? colorOf(datapoint.getShape()) : PanelScreen.GRAY;
    }

    private void draw(Placed placed) {
        final Datapoint datapoint = placed.datapoint;
        final int color = colorOf(datapoint);
        final List<Vec3> positions = placed.positions;
        switch (datapoint.getShape()) {
            case POINT, PERSPECTIVE -> {
                // A person shows as a figure, which faces the right way by itself
                final boolean person = isPerson(datapoint);
                if (person && datapoint.getId() != null) {
                    break;
                }
                final AABB space = person ? personAt(placed.positions.getFirst()) : placed.bounds;
                final Vec3 from = space.getCenter();
                // The real model stands in its box
                WorldMarks.box(space, color, !person && (modelsHidden || !hasModel(datapoint)));
                if (datapoint.getShape() == Shape.PERSPECTIVE) {
                    WorldMarks.arrow(from, from.add(Vec3.directionFromRotation(datapoint.getPitch(), datapoint.getYaw()).scale(1.2)), color);
                }
            }
            case BOX, POLYGON -> {
                for (int index = 0; index + 1 < positions.size(); index += 2) {
                    WorldMarks.box(blocks(positions.get(index), positions.get(index + 1)), color, true);
                }
            }
            case PATH -> {
                for (int index = 0; index + 1 < positions.size(); index++) {
                    WorldMarks.arrow(positions.get(index), positions.get(index + 1), color);
                }
                for (int index = 0; index < positions.size(); index++) {
                    final Datapoint.Position stop = datapoint.getPositions().get(index);
                    // Another color than the route, also while that is white
                    WorldMarks.arrow(positions.get(index), positions.get(index).add(Vec3.directionFromRotation(stop.getPitch(), stop.getYaw())), colorOf(Shape.PERSPECTIVE));
                }
            }
        }
    }

    private WorldMarks.Label label(Placed placed) {
        final Datapoint datapoint = placed.datapoint;
        final Vec3 middle = placed.bounds.getCenter();
        final double top = isPerson(datapoint) ? placed.positions.getFirst().y + PERSON_HEIGHT : placed.bounds.maxY;
        return new WorldMarks.Label(nameOf(datapoint), new Vec3(middle.x, top + 0.4, middle.z), colorOf(datapoint), NAME_SCALE);
    }

    /** Shapes are told apart by their color as well. */
    private static int colorOf(Shape shape) {
        return switch (shape) {
            case POINT -> 0xFFFFD75E;
            case PERSPECTIVE -> 0xFFFF8AD8;
            case BOX -> 0xFF55B4FF;
            case POLYGON -> 0xFFC79BFF;
            case PATH -> PanelScreen.ORANGE;
        };
    }

    /** What it is, and which one when something in it says so. */
    String nameOf(Datapoint datapoint) {
        final DatapointType type = types.get(datapoint.getType());
        if (type == null) {
            return datapoint.getName();
        }
        return type.getProperties().stream()
                .filter(property -> property.getKind() == DatapointProperty.Kind.ID || property.getKey().equals("name")
                        || property.getKey().equals("model") && type.getId().equals(Datapoint.MODEL) || property.getKey().equals(type.getRegionProperty()))
                .map(property -> datapoint.getProperties().get(property.getKey())).filter(Objects::nonNull).findFirst()
                .map(value -> type.getName() + ": " + value).orElse(type.getName());
    }

    private boolean isPerson(Datapoint datapoint) {
        final DatapointType type = types.get(datapoint.getType());
        return type != null && type.isPerson();
    }

    /** Draws the names, a figure where someone stands in the game, and the structures that the game places. */
    void drawInWorld(LevelRenderContext context) {
        final Minecraft client = Minecraft.getInstance();
        if (!isShown(client)) {
            return;
        }
        if (figure == null || figure.level() != level) {
            figure = new ClientMannequin(level, client.playerSkinRenderCache());
            // It can't be drawn without one
            figure.setId(Integer.MIN_VALUE);
        }
        final Vec3 camera = context.levelState().cameraRenderState.pos;
        for (Placed placed : near(camera)) {
            if (isPerson(placed.datapoint)) {
                submitFigure(context, placed, false);
            }
        }
        if (preview != null && isPerson(preview.datapoint)) {
            submitFigure(context, preview, true);
        }
        if (!structuresHidden) {
            Stream.concat(near(camera).stream(), Stream.ofNullable(preview)).filter(placed -> types.containsKey(placed.datapoint.getType()))
                    .forEach(placed -> structures.draw(context, level, typeOf(placed.datapoint), placed.datapoint));
        }
        // A build can have hundreds of models
        WorldMarks.labels(context, near(camera).stream().filter(placed -> !isModel(placed) || placed.datapoint.getId().equals(marked)).map(this::label).toList());
    }

    private void submitFigure(LevelRenderContext context, Placed placed, boolean faint) {
        final Vec3 camera = context.levelState().cameraRenderState.pos;
        final Vec3 feet = placed.positions.getFirst();
        figure.snapTo(feet, placed.datapoint.getYaw(), placed.datapoint.getPitch());
        figure.setYBodyRot(placed.datapoint.getYaw());
        figure.setYHeadRot(placed.datapoint.getYaw());
        figure.setOldPosAndRot();
        figure.yBodyRotO = figure.yBodyRot;
        figure.yHeadRotO = figure.yHeadRot;
        final EntityRenderDispatcher renderer = Minecraft.getInstance().getEntityRenderDispatcher();
        final EntityRenderState state = renderer.extractEntity(figure, 1);
        if (faint && state instanceof LivingEntityRenderState living) {
            // The way a spectator sees someone who is invisible
            living.isInvisible = true;
            living.isInvisibleToPlayer = false;
        }
        renderer.submit(state, context.levelState().cameraRenderState, feet.x - camera.x, feet.y - camera.y, feet.z - camera.z,
                context.poseStack(), context.submitNodeCollector());
    }

    /** Any server can send types, and a broken one would crash the game. */
    private static boolean isUsable(@Nullable DatapointType type) {
        return type != null && type.getId() != null && type.getName() != null && type.getGroup() != null
                && isFull(type.getShapes()) && isFull(type.getProperties())
                && type.getProperties().stream().allMatch(property -> property.getKey() != null && property.getName() != null && property.getKind() != null);
    }

    private static boolean isUsable(@Nullable Datapoint datapoint) {
        return datapoint != null && datapoint.getId() != null && datapoint.getName() != null && datapoint.getShape() != null
                && datapoint.getProperties() != null && isFull(datapoint.getPositions()) && !datapoint.getPositions().isEmpty()
                && Stream.of(datapoint.getYaw(), datapoint.getPitch()).allMatch(Float::isFinite)
                && datapoint.getPositions().stream().flatMap(at -> Stream.of(at.getX(), at.getY(), at.getZ(), (double) at.getYaw(), (double) at.getPitch())).allMatch(Double::isFinite);
    }

    private static boolean isFull(@Nullable List<?> list) {
        return list != null && list.stream().allMatch(Objects::nonNull);
    }

    private static AABB personAt(Vec3 feet) {
        return AABB.ofSize(feet, 0.6, 0, 0.6).expandTowards(0, PERSON_HEIGHT, 0);
    }

    /** The blocks at both corners and everything between them. */
    private static AABB blocks(Vec3 one, Vec3 other) {
        return new AABB(Math.floor(Math.min(one.x, other.x)), Math.floor(Math.min(one.y, other.y)), Math.floor(Math.min(one.z, other.z)),
                Math.floor(Math.max(one.x, other.x)) + 1, Math.floor(Math.max(one.y, other.y)) + 1, Math.floor(Math.max(one.z, other.z)) + 1);
    }

    /** A datapoint with what is worked out from it once. */
    private static final class Placed {

        private final Datapoint datapoint;
        private final List<Vec3> positions;
        /** The space it takes up. */
        private final AABB bounds;

        private Placed(Datapoint datapoint) {
            this.datapoint = datapoint;
            this.positions = datapoint.getPositions().stream().map(at -> new Vec3(at.getX(), at.getY(), at.getZ())).toList();
            this.bounds = switch (datapoint.getShape()) {
                case POINT -> AABB.ofSize(positions.getFirst(), 0.3, 0.3, 0.3);
                case PERSPECTIVE -> {
                    final double wide = hasModel(datapoint) ? ModelTool.sizeOf(datapoint.getProperties()) : 0.6;
                    yield AABB.ofSize(positions.getFirst(), wide, wide, wide).move(0, wide / 2, 0);
                }
                case BOX, POLYGON -> positions.stream().map(at -> blocks(at, at)).reduce(AABB::minmax).orElseThrow();
                case PATH -> positions.stream().map(at -> new AABB(at, at)).reduce(AABB::minmax).orElseThrow();
            };
        }

        /** What can be aimed at. */
        private Stream<AABB> space(boolean person) {
            return switch (datapoint.getShape()) {
                case POINT, PERSPECTIVE -> Stream.of(person ? personAt(positions.getFirst()) : bounds);
                case BOX, POLYGON -> IntStream.range(0, positions.size() / 2).mapToObj(index -> blocks(positions.get(index * 2), positions.get(index * 2 + 1)));
                // A line is too thin to aim at, but its corners aren't
                case PATH -> positions.stream().map(at -> AABB.ofSize(at, 0.6, 0.6, 0.6));
            };
        }
    }
}
