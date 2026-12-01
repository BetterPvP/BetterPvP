package me.mykindos.betterpvp.core.framework.delayedactions;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Actions that take a moment to finish, cancelled when the player moves, teleports or is hit.
 */
public final class DelayedActionsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    DelayedActionsFeature(DelayedActionListener delayedActionListener) {
        this.listeners = List.of(delayedActionListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
