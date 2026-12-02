package me.mykindos.betterpvp.core.access;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.access.listener.ItemAccessListener;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Keeping players from using, hitting with or wearing items they don't have access to yet.
 */
public final class ItemAccessFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ItemAccessFeature(ItemAccessListener itemAccessListener) {
        this.listeners = List.of(itemAccessListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
