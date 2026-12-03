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
    private final UUIDController controller;

    @Inject
    ItemUuidsFeature(UUIDBuilder builder, UUIDController controller, UuidHolderListener holders,
                     UuidInventoryListener inventories, UuidWorldListener world) {
        // The builder adds its item builder when built, so taking it is all it needs
        this.listeners = List.of(holders, inventories, world);
        this.controller = controller;
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(controller);
    }
}
