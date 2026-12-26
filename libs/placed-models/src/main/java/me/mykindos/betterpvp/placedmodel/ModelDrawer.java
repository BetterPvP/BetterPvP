package me.mykindos.betterpvp.placedmodel;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import dev.brauw.golem.api.Forma;
import dev.brauw.golem.api.ModelsLoadedEvent;
import dev.brauw.golem.api.Play;
import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.format.Animation;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Marker;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.slf4j.Logger;

/**
 * Keeps a model in the world for every marker of one. Markers come and go with their chunk, so a model is there exactly as
 * long as its marker is loaded, and nothing of it is ever saved. When it runs, it catches up with the markers that a world shows
 * without having them.
 */
@RequiredArgsConstructor
public class ModelDrawer implements Listener, Runnable {

    /** Golem can start later than the plugin that this runs in. */
    private final Supplier<Forma> forma;
    private final Logger logger;
    /** By the marker's number on this server, since the markers of two copies of a world have the same id. */
    private final Map<Integer, ShownModel> shown = new HashMap<>();
    /** What was logged, since one missing model can stand in a world a hundred times. */
    private final Set<String> reported = new HashSet<>();
    /** The players who chose not to see any. */
    private final Set<UUID> blind = new HashSet<>();
    private Set<Marker> unplaced = Set.of();
    private boolean isLoaded;

    /** Golem has no models before the first of these, and a later one can bring changed models. */
    @EventHandler
    public void onModelsLoaded(ModelsLoadedEvent event) {
        isLoaded = true;
        shown.values().forEach(ShownModel::remove);
        shown.clear();
        reported.clear();
        unplaced = Set.of();
        for (World world : Bukkit.getWorlds()) {
            world.getEntitiesByClass(Marker.class).forEach(this::draw);
        }
    }

    @EventHandler
    public void onAdded(EntityAddToWorldEvent event) {
        if (isLoaded) {
            draw(event.getEntity());
        }
    }

    @Override
    public void run() {
        if (!isLoaded) {
            return;
        }
        final Set<Marker> now = Bukkit.getWorlds().stream().flatMap(world -> PlacedModel.shownIn(world).stream()).collect(Collectors.toSet());
        unplaced.stream().filter(marker -> !now.contains(marker)).forEach(this::erase);
        now.stream().filter(marker -> !unplaced.contains(marker)).forEach(this::draw);
        unplaced = now;
    }

    @EventHandler
    public void onRemoved(EntityRemoveFromWorldEvent event) {
        erase(event.getEntity());
    }

    /** Hides every model from one player, those that are still to come included, until they leave. */
    public void setHidden(Player player, boolean hidden) {
        if (hidden ? blind.add(player.getUniqueId()) : blind.remove(player.getUniqueId())) {
            shown.values().forEach(model -> model.setHidden(player, hidden));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        blind.remove(event.getPlayer().getUniqueId());
    }

    private void erase(Entity marker) {
        final ShownModel model = shown.remove(marker.getEntityId());
        if (model != null) {
            model.remove();
        }
    }

    private void draw(Entity marker) {
        PlacedModel.of(marker).ifPresent(placed -> forma.get().spawn(placed.getModel(), marker.getLocation()).ifPresentOrElse(model -> {
            model.setSize(placed.getSize());
            dress(marker, model, placed);
            // In the tick it is made, so that it never shows for them
            blind.forEach(id -> model.setHidden(Bukkit.getPlayer(id), true));
            shown.put(marker.getEntityId(), model);
        }, () -> report(marker, "model", placed.getModel())));
    }

    /** Gives a model everything but its size and place. */
    void dress(Entity marker, ShownModel model, PlacedModel placed) {
        if (placed.getSkin() != null && !model.setSkin(placed.getSkin())) {
            report(marker, "skin", placed.getSkin());
        }
        if (placed.getColor() != null) {
            ModelColors.parse(placed.getColor()).ifPresent(colors -> {
                model.setColour(colors.getOverall());
                colors.getByBone().forEach(model::setColour);
            });
        }
        final String animation = Objects.requireNonNullElse(placed.getAnimation(), "idle");
        if (model.getAnimations().play(Play.builder().animation(animation).speed(placed.getSpeed()).loop(Animation.Loop.LOOP).build()).isEmpty() && placed.getAnimation() != null) {
            report(marker, "animation of " + placed.getModel(), placed.getAnimation());
        }
    }

    private void report(Entity marker, String kind, String name) {
        if (reported.add(kind + " " + name)) {
            logger.warn("There is no {} {}, which is placed in {} at {}, {}, {}", kind, name, marker.getWorld().getKey(),
                    marker.getLocation().getBlockX(), marker.getLocation().getBlockY(), marker.getLocation().getBlockZ());
        }
    }
}
