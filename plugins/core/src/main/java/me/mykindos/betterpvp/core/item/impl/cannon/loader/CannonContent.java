package me.mykindos.betterpvp.core.item.impl.cannon.loader;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonProp;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonRecord;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonService;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonStore;
import me.mykindos.betterpvp.core.scene.SceneObject;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.world.content.WorldContent;
import me.mykindos.betterpvp.core.world.content.WorldContentScope;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

/**
 * Rebuilds the player-placed cannons of each world from {@link CannonStore} as that world loads, so cannons in unloaded
 * chunks are known about without being spawned and none can be lost because its chunk was cold at boot.
 */
@Singleton
public class CannonContent implements WorldContent {

    private final CannonStore store;
    private final CannonService service;
    private final SceneObjectRegistry registry;

    @Inject
    CannonContent(CannonStore store, CannonService service, SceneObjectRegistry registry) {
        this.store = store;
        this.service = service;
        this.registry = registry;
    }

    /**
     * The store is only read here. A world going away must never delete the cannons standing in it.
     * <p>
     * A cannon already standing, because it was placed since the world loaded, is taken over rather than restored a
     * second time, which also makes it go away with its world.
     */
    @Override
    public void install(@NotNull World world, @NotNull RegionIndex regions, @NotNull WorldContentScope scope) {
        for (CannonRecord record : store.all()) {
            if (!record.getWorld().equals(world.getName())) {
                continue;
            }

            final SceneObject standing = registry.getObjectByPersistentId(record.getId());
            if (standing != null) {
                scope.adopt(standing);
                continue;
            }

            final CannonProp prop = service.restore(record);
            if (prop != null) {
                scope.adopt(prop);
            }
        }
    }
}
