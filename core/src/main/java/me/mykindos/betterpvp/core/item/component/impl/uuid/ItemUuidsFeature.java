package me.mykindos.betterpvp.core.item.component.impl.uuid;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Gives unique items their UUID and follows each one as it moves between players, containers and the world.
 */
public final class ItemUuidsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ItemUuidsFeature(UUIDBuilder builder, UUIDController controller, UuidHolderListener holders,
                     UuidInventoryListener inventories, UuidWorldListener world) {
        this.listeners = List.of(builder, controller, holders, inventories, world);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
