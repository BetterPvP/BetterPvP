package me.mykindos.betterpvp.core.mob;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;

/**
 * Removes the mobs that would be, or were, saved with a world that goes away. Whatever spawned them starts over, so nothing
 * would ever take them away.
 */
@Singleton
public class LeftOverMobs implements Listener {

    private final Mobs mobs;

    @Inject
    LeftOverMobs(Mobs mobs) {
        this.mobs = mobs;
    }

    @EventHandler
    void onLoad(EntitiesLoadEvent event) {
        event.getEntities().stream().filter(mobs::isLeftOver).toList().forEach(Entity::remove);
    }

    /** The world can be loaded again before the server restarts, and its mobs would not count as left over then. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    void onUnload(WorldUnloadEvent event) {
        event.getWorld().getEntities().stream().filter(mobs::isSpawnedHere).toList().forEach(Entity::remove);
    }
}
