package me.mykindos.betterpvp.core.scene.controller;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.scene.SceneEntity;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import org.bukkit.event.Listener;

/**
 * Drives per-tick behaviour for all registered {@link SceneEntity} instances.
 * <p>
 * Replaces the old {@code NPCTicker}, which was limited to NPC objects.
 * Any {@link SceneEntity} (NPC or prop) with attached behaviors is ticked here.
 * Entities with no behaviors incur only the cost of an empty list iteration.
 */
@Singleton
public class SceneTicker implements Listener {

    private final SceneObjectRegistry registry;

    @Inject
    SceneTicker(SceneObjectRegistry registry) {
        this.registry = registry;
    }

    @UpdateEvent
    public void onUpdate() {
        for (SceneEntity entity : registry.getObjects(SceneEntity.class)) {
            // Dormant (despawned) objects have no entity and no live behaviours - skip them so hundreds of
            // out-of-render props cost nothing per tick.
            if (entity.isMaterialized()) {
                entity.tick();
            }
        }
    }

}
