package me.mykindos.betterpvp.core.mob;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;

/**
 * Removes the mobs that were saved with a world when the server went down. Whatever spawned them starts over, so nothing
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
}
