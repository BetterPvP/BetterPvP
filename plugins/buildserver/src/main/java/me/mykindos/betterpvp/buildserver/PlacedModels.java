package me.mykindos.betterpvp.buildserver;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import dev.brauw.golem.api.Forma;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import me.mykindos.betterpvp.buildmod.protocol.AimModel;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.buildmod.protocol.DatapointChanged;
import me.mykindos.betterpvp.buildmod.protocol.DatapointRemoved;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import me.mykindos.betterpvp.placedmodel.ModelColors;
import me.mykindos.betterpvp.placedmodel.ModelDrawer;
import me.mykindos.betterpvp.placedmodel.PlacedModel;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Marker;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The models that stand in builds. The mod changes them the way it changes datapoints, but they are part of the world. So
 * everyone hears of one whenever its marker comes or goes, also when WorldEdit pastes it or its chunk loads.
 */
@Singleton
class PlacedModels implements Listener {

    /** No saved datapoint is of this type, since none has an empty name. */
    static final DatapointType TYPE = DatapointType.builder().id(Datapoint.MODEL).name("Model").group("Models").shape(Shape.PERSPECTIVE).region("")
            .property(DatapointProperty.of("model", Kind.MODEL, "Model", "What it looks like").require())
            .property(DatapointProperty.of("size", Kind.NUMBER, "Size", "How many times as large as it was made, up to 16"))
            .property(DatapointProperty.of("animation", Kind.ANIMATION, "Animation", "What it plays all the time, idle if this is empty"))
            .property(DatapointProperty.of("speed", Kind.NUMBER, "Speed", "How many times as fast it moves, up to 10, and 0 to stand still"))
            .property(DatapointProperty.of("skin", Kind.MODEL, "Skin", "The model whose look it takes"))
            .property(DatapointProperty.of("color", Kind.COLOR, "Colour", "Hex or a colour name, for all of it or as bone=colour"))
            .build();
    private static final float SMALLEST = 0.05F;
    private static final float LARGEST = 16;
    private static final float SLOWEST = 0.01F;
    private static final float FASTEST = 10;
    private static final double MOST_ROOM = 64;

    private final BuildServerPlugin plugin;
    private final DatapointChecks checks;
    private final Forma forma;
    private final ModelDrawer drawer;
    /** What took the place of each marker that changed. Someone else can still have the old one open. */
    private final Map<UUID, UUID> newer = new HashMap<>();

    @Inject
    PlacedModels(BuildServerPlugin plugin, DatapointChecks checks, Forma forma, ModelDrawer drawer) {
        this.plugin = plugin;
        this.checks = checks;
        this.forma = forma;
        this.drawer = drawer;
    }

    /** Those in the chunks that are loaded. */
    List<Datapoint> in(World world) {
        return world.getEntitiesByClass(Marker.class).stream().flatMap(marker -> read(marker).stream()).toList();
    }

    Optional<Datapoint> find(World world, String id) {
        return marker(world, id).flatMap(PlacedModels::read);
    }

    private Optional<Entity> marker(World world, @Nullable String id) {
        try {
            UUID newest = id == null ? null : UUID.fromString(id);
            while (newer.containsKey(newest)) {
                newest = newer.get(newest);
            }
            return Optional.ofNullable(newest).map(world::getEntity).filter(entity -> PlacedModel.of(entity).isPresent());
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static Optional<Datapoint> read(Entity marker) {
        return PlacedModel.of(marker).map(model -> {
            final Map<String, String> properties = new LinkedHashMap<>(Map.of("model", model.getModel()));
            if (model.getSize() != 1) {
                properties.put("size", String.valueOf(model.getSize()));
            }
            if (model.getSpeed() != 1) {
                properties.put("speed", String.valueOf(model.getSpeed()));
            }
            put(properties, "skin", model.getSkin());
            put(properties, "color", model.getColor());
            put(properties, "animation", model.getAnimation());
            final Location at = marker.getLocation();
            return new Datapoint(marker.getUniqueId().toString(), TYPE.getId(), "", Shape.PERSPECTIVE,
                    List.of(new Datapoint.Position(at.getX(), at.getY(), at.getZ())), at.getYaw(), 0, properties);
        });
    }

    private static void put(Map<String, String> properties, String key, @Nullable String value) {
        if (value != null) {
            properties.put(key, value);
        }
    }

    /** Places a model, in place of the one with its id if it has any. Answers what is wrong with it otherwise. */
    Optional<DatapointChecks.Problem> put(World world, Datapoint wanted) {
        final Entity old = marker(world, wanted.getId()).orElse(null);
        if (old == null && wanted.getId() != null) {
            return Optional.of(new DatapointChecks.Problem(null, Component.translatable("buildserver.model.gone")));
        }
        final Optional<DatapointChecks.Problem> problem = check(wanted);
        if (problem.isPresent()) {
            return problem;
        }
        final Entity placed = placedOf(wanted).place(placeOf(world, wanted));
        if (old != null) {
            newer.put(old.getUniqueId(), placed.getUniqueId());
            old.remove();
        }
        return Optional.empty();
    }

    /** Shows a builder what they are about to place or look at, and nothing when it can't be placed. */
    void aim(Player player, AimModel aim) {
        final Datapoint wanted = aim.getModel();
        if (wanted == null || !(aim.getRoom() >= 0 && aim.getRoom() <= MOST_ROOM) || BuildNames.of(player.getWorld()).isEmpty()
                || !checks.isReadable(wanted) || !TYPE.getId().equals(wanted.getType())
                || check(SavedDatapoints.tidy(wanted, TYPE)).isPresent()) {
            PlacedModel.stopAiming(plugin, player);
            return;
        }
        final PlacedModel model = placedOf(SavedDatapoints.tidy(wanted, TYPE));
        final Location at = placeOf(player.getWorld(), wanted);
        if (aim.getRoom() == 0) {
            model.aim(plugin, player, at);
        } else {
            model.preview(plugin, player, at, aim.getRoom());
        }
    }

    /** The one in their hand keeps showing. */
    void hide(Player player, boolean hidden) {
        drawer.setHidden(player, hidden);
    }

    /** Empty for a model this server doesn't have as well. */
    List<String> animationsOf(String model) {
        return forma.model(model).map(found -> found.getAnimations().keySet().stream().sorted().toList()).orElse(List.of());
    }

    @EventHandler
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        PlacedModel.stopAiming(plugin, event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        PlacedModel.stopAiming(plugin, event.getPlayer());
    }

    static Location placeOf(World world, Datapoint model) {
        final Datapoint.Position at = model.getPositions().getFirst();
        return new Location(world, at.getX(), at.getY(), at.getZ(), model.getYaw(), 0);
    }

    static PlacedModel placedOf(Datapoint model) {
        final Map<String, String> properties = model.getProperties();
        return PlacedModel.builder().model(properties.get("model")).size(number(properties, "size")).speed(number(properties, "speed")).skin(properties.get("skin"))
                .color(properties.get("color")).animation(properties.get("animation")).build();
    }

    private static float number(Map<String, String> properties, String key) {
        return Float.parseFloat(properties.getOrDefault(key, "1"));
    }

    /** What keeps a model from being placed. */
    Optional<DatapointChecks.Problem> check(Datapoint model) {
        final Optional<DatapointChecks.Problem> problem = checks.find(model, null, List.of());
        if (problem.isPresent()) {
            return problem;
        }
        final Map<String, String> properties = model.getProperties();
        final float size = number(properties, "size");
        if (size < SMALLEST || size > LARGEST) {
            return invalid("size");
        }
        final float speed = number(properties, "speed");
        if (speed > FASTEST || speed > 0 && speed < SLOWEST) {
            return invalid("speed");
        }
        if (properties.containsKey("color") && ModelColors.parse(properties.get("color")).isEmpty()) {
            return invalid("color");
        }
        return Optional.empty();
    }

    private static Optional<DatapointChecks.Problem> invalid(String property) {
        return Optional.of(new DatapointChecks.Problem(property, DatapointChecks.message("value", TYPE.property(property).getName())));
    }

    /** Answers whether there was one with this id. */
    boolean remove(World world, String id) {
        final Optional<Entity> marker = marker(world, id);
        marker.ifPresent(Entity::remove);
        return marker.isPresent();
    }

    @EventHandler
    public void onAdded(EntityAddToWorldEvent event) {
        if (BuildNames.of(event.getWorld()).isPresent()) {
            read(event.getEntity()).ifPresent(model -> ModMessages.sendAll(plugin, event.getWorld(), new DatapointChanged(model)));
        }
    }

    @EventHandler
    public void onRemoved(EntityRemoveFromWorldEvent event) {
        if (BuildNames.of(event.getWorld()).isPresent()) {
            read(event.getEntity()).ifPresent(model -> ModMessages.sendAll(plugin, event.getWorld(), new DatapointRemoved(model.getId())));
        }
    }
}
