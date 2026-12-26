package me.mykindos.betterpvp.placedmodel;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Value;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Marker;
import org.bukkit.entity.Player;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

/**
 * A model that is only there to look at. A marker in the world holds it, an entity that players never see or touch, so it
 * is saved, copied and turned along with the blocks around it. Its place and the way it faces are those of the marker.
 * Nothing in it says how models are drawn.
 */
@Value
@Builder(toBuilder = true)
public class PlacedModel {

    /** Where its marker keeps the name of the model, and that of the one whose look it takes. */
    public static final NamespacedKey MODEL = key("model");
    public static final NamespacedKey SKIN = key("skin");
    private static final NamespacedKey SIZE = key("size");
    private static final NamespacedKey SPEED = key("speed");
    private static final NamespacedKey COLOR = key("color");
    private static final NamespacedKey ANIMATION = key("animation");
    private static final NamespacedKey ROOM = key("room");

    /** The name of the datapoint that a model is in a structure file. Its place and direction are those of the model. */
    public static final String DATAPOINT = "placed_model";
    private static final Pattern NUMBER_TAG = Pattern.compile("\\d+(\\.\\d+)?");
    private static final String AIMED = "betterpvp:aimed_model";
    private static final String SHOWN = "betterpvp:shown_models";

    /** The name of its file, in lower case and without the ending. */
    String model;
    /** The model that its bones look like instead. */
    @Nullable String skin;
    @Builder.Default float size = 1;
    /** How fast its animation plays. At 0 it stands still. */
    @Builder.Default float speed = 1;
    /** What {@link ModelColors} reads. */
    @Nullable String color;
    /** What it plays all the time. Null for the animation {@code idle}, if it has that. */
    @Nullable String animation;

    private static NamespacedKey key(String name) {
        return new NamespacedKey("betterpvp", "placed_" + name);
    }

    /** The model that an entity stands for, if it is a marker of one. */
    public static Optional<PlacedModel> of(Entity entity) {
        final PersistentDataContainer data = entity.getPersistentDataContainer();
        if (!(entity instanceof Marker) || !data.has(MODEL, PersistentDataType.STRING)) {
            return Optional.empty();
        }
        return Optional.of(new PlacedModel(data.get(MODEL, PersistentDataType.STRING), data.get(SKIN, PersistentDataType.STRING),
                data.getOrDefault(SIZE, PersistentDataType.FLOAT, 1F), data.getOrDefault(SPEED, PersistentDataType.FLOAT, 1F), data.get(COLOR, PersistentDataType.STRING),
                data.get(ANIMATION, PersistentDataType.STRING)));
    }

    /** Puts it in the world. The marker has its data before anything hears of it. */
    public Marker place(Location at) {
        return at.getWorld().spawn(at, Marker.class, marker -> write(marker, at));
    }

    private void write(Marker marker, Location at) {
        // The game leaves out which way a new marker faces
        marker.setRotation(at.getYaw(), 0);
        final PersistentDataContainer data = marker.getPersistentDataContainer();
        data.set(MODEL, PersistentDataType.STRING, model);
        data.set(SIZE, PersistentDataType.FLOAT, size);
        if (speed != 1) {
            data.set(SPEED, PersistentDataType.FLOAT, speed);
        }
        set(data, SKIN, skin);
        set(data, COLOR, color);
        set(data, ANIMATION, animation);
    }

    /** A marker of it that is never in the world, so it isn't saved or copied. */
    public Marker unplaced(Location at) {
        final Marker marker = at.getWorld().createEntity(at, Marker.class);
        write(marker, at);
        return marker;
    }

    /** Shows it to one player alone, who is about to place it there. */
    public void aim(Plugin plugin, Player player, Location at) {
        player.setMetadata(AIMED, new FixedMetadataValue(plugin, unplaced(at)));
    }

    /** Shows it to one player alone with its middle at a place, as large as fits in so many blocks. */
    public void preview(Plugin plugin, Player player, Location middle, double room) {
        final Marker marker = unplaced(middle);
        marker.getPersistentDataContainer().set(ROOM, PersistentDataType.DOUBLE, room);
        player.setMetadata(AIMED, new FixedMetadataValue(plugin, marker));
    }

    /** How many blocks a model that is only looked at has to fit in. Empty for one that is about to be placed. */
    public static Optional<Double> roomOf(Marker marker) {
        return Optional.ofNullable(marker.getPersistentDataContainer().get(ROOM, PersistentDataType.DOUBLE));
    }

    public static void stopAiming(Plugin plugin, Player player) {
        player.removeMetadata(AIMED, plugin);
    }

    /** The marker of the model that a player is about to place, or looks at. */
    public static Optional<Marker> aimedBy(Player player) {
        return player.getMetadata(AIMED).stream().findFirst().map(value -> (Marker) value.value());
    }

    /** Shows {@link #unplaced} models to everyone in a world, in place of those it showed before. */
    public static void show(Plugin plugin, World world, List<Marker> markers) {
        if (markers.isEmpty()) {
            world.removeMetadata(SHOWN, plugin);
        } else {
            world.setMetadata(SHOWN, new FixedMetadataValue(plugin, List.copyOf(markers)));
        }
    }

    /** The markers of the models that show in a world without being placed there. */
    public static List<Marker> shownIn(World world) {
        return world.getMetadata(SHOWN).stream().findFirst().map(value -> (List<Marker>) value.value()).orElse(List.of());
    }

    /** The tags of its datapoint in a structure file. */
    public Set<String> toTags() {
        final Set<String> tags = new LinkedHashSet<>(List.of("model:" + model, "size:" + size));
        if (speed != 1) {
            tags.add("speed:" + speed);
        }
        Optional.ofNullable(skin).map("skin:"::concat).ifPresent(tags::add);
        Optional.ofNullable(color).map("color:"::concat).ifPresent(tags::add);
        Optional.ofNullable(animation).map("animation:"::concat).ifPresent(tags::add);
        return tags;
    }

    /** The other way round, or empty for a datapoint without a model and a size. A structure can add tags of its own. */
    public static Optional<PlacedModel> ofTags(Set<String> tags) {
        final Map<String, String> values = tags.stream().map(tag -> tag.split(":", 2)).filter(tag -> tag.length == 2)
                .collect(Collectors.toMap(tag -> tag[0], tag -> tag[1], (first, second) -> first));
        if (!values.containsKey("model") || !NUMBER_TAG.matcher(values.getOrDefault("size", "")).matches()
                || !NUMBER_TAG.matcher(values.getOrDefault("speed", "1")).matches()) {
            return Optional.empty();
        }
        return Optional.of(new PlacedModel(values.get("model"), values.get("skin"), Float.parseFloat(values.get("size")),
                Float.parseFloat(values.getOrDefault("speed", "1")), values.get("color"), values.get("animation")));
    }

    private static void set(PersistentDataContainer data, NamespacedKey key, @Nullable String value) {
        if (value != null) {
            data.set(key, PersistentDataType.STRING, value);
        }
    }
}
