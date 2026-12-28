package me.mykindos.betterpvp.core.world.settler.presence;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import me.mykindos.betterpvp.core.utilities.events.GetEntityRelationshipEvent;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/** Makes settlers everyone's friends, so abilities against enemies pass them. */
@Singleton
public class SettlerRelations implements Listener {

    private final SceneObjectRegistry registry;

    @Inject
    SettlerRelations(SceneObjectRegistry registry) {
        this.registry = registry;
    }

    @EventHandler(priority = EventPriority.HIGH)
    void onRelationship(GetEntityRelationshipEvent event) {
        if (isSettler(event.getEntity()) || isSettler(event.getTarget())) {
            event.setEntityProperty(EntityProperty.FRIENDLY);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    void onFetchNearby(FetchNearbyEntityEvent<?> event) {
        event.getEntities().stream()
                .filter(entry -> isSettler(entry.getKey()))
                .forEach(entry -> entry.setValue(EntityProperty.FRIENDLY));
    }

    private boolean isSettler(LivingEntity entity) {
        return registry.getObject(entity, SettlerNPC.class) != null;
    }
}
