package me.mykindos.betterpvp.placedmodel;

import java.util.Optional;
import lombok.Builder;
import lombok.Value;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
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

    private static final NamespacedKey MODEL = key("model");
    private static final NamespacedKey SKIN = key("skin");
    private static final NamespacedKey SIZE = key("size");
    private static final NamespacedKey COLOR = key("color");
    private static final NamespacedKey ANIMATION = key("animation");

    private static final String AIMED = "betterpvp:aimed_model";

    /** The name of its file, in lower case and without the ending. */
    String model;
    /** The model that its bones look like instead. */
    @Nullable String skin;
    @Builder.Default float size = 1;
    /** What {@link ModelColors} reads. */
    @Nullable String color;
    /** What it plays all the time. */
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
                data.getOrDefault(SIZE, PersistentDataType.FLOAT, 1F), data.get(COLOR, PersistentDataType.STRING),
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
        set(data, SKIN, skin);
        set(data, COLOR, color);
        set(data, ANIMATION, animation);
    }

    /** Shows it to one player alone, who is about to place it there. Their marker is never in the world. */
    public void aim(Plugin plugin, Player player, Location at) {
        final Marker marker = at.getWorld().createEntity(at, Marker.class);
        write(marker, at);
        player.setMetadata(AIMED, new FixedMetadataValue(plugin, marker));
    }

    public static void stopAiming(Plugin plugin, Player player) {
        player.removeMetadata(AIMED, plugin);
    }

    /** The marker of the model that a player is about to place. */
    public static Optional<Marker> aimedBy(Player player) {
        return player.getMetadata(AIMED).stream().findFirst().map(value -> (Marker) value.value());
    }

    private static void set(PersistentDataContainer data, NamespacedKey key, @Nullable String value) {
        if (value != null) {
            data.set(key, PersistentDataType.STRING, value);
        }
    }
}
