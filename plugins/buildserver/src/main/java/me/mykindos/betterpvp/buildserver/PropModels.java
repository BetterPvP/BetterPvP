package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.placedmodel.PlacedModel;
import org.bukkit.World;
import org.bukkit.entity.Marker;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldUnloadEvent;

/** Shows the model of each prop in a build. The game puts those up itself, so they are never part of the world. */
@Singleton
class PropModels implements Listener {

    private final BuildServerPlugin plugin;
    private final PlacedModels models;
    /** What shows in each world, so that a prop that stays the same keeps its marker and doesn't flicker. */
    private final Map<UUID, Map<Datapoint, Marker>> shown = new HashMap<>();

    @Inject
    PropModels(BuildServerPlugin plugin, PlacedModels models) {
        this.plugin = plugin;
        this.models = models;
    }

    /** The model that a prop looks like. */
    static Datapoint modelOf(Datapoint prop) {
        final Map<String, String> properties = new LinkedHashMap<>(prop.getProperties());
        final String animation = properties.remove("idle");
        properties.keySet().removeIf(key -> PlacedModels.TYPE.getProperties().stream().noneMatch(property -> property.getKey().equals(key)));
        if (animation != null) {
            properties.put("animation", animation);
        }
        return new Datapoint(null, Datapoint.MODEL, "", prop.getShape(), prop.getPositions(), prop.getYaw(), 0, properties);
    }

    /** Shows those among all datapoints of a world, in place of what showed there. */
    void show(World world, List<Datapoint> datapoints) {
        final Map<Datapoint, Marker> before = shown.getOrDefault(world.getUID(), Map.of());
        final Map<Datapoint, Marker> now = new LinkedHashMap<>();
        for (Datapoint datapoint : datapoints) {
            if (before.containsKey(datapoint)) {
                now.put(datapoint, before.get(datapoint));
            } else if (Datapoint.PROP.equals(datapoint.getType())) {
                final Datapoint model = SavedDatapoints.tidy(modelOf(datapoint), PlacedModels.TYPE);
                if (models.check(model).isEmpty()) {
                    now.put(datapoint, PlacedModels.placedOf(model).unplaced(PlacedModels.placeOf(world, model)));
                }
            }
        }
        shown.put(world.getUID(), now);
        PlacedModel.show(plugin, world, List.copyOf(now.values()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onUnload(WorldUnloadEvent event) {
        shown.remove(event.getWorld().getUID());
        PlacedModel.show(plugin, event.getWorld(), List.of());
    }
}
