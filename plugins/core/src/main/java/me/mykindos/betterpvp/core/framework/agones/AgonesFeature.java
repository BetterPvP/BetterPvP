package me.mykindos.betterpvp.core.framework.agones;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Tells Agones when this server is ready and how full it is, and empties the server before it stops on SIGTERM, on a
 * rollout of a newer version and on /stop.
 */
public final class AgonesFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    AgonesFeature(AgonesLifecycle agonesLifecycle, ServerDrain serverDrain, StopCommandDrain stopCommandDrain) {
        this.listeners = List.of(agonesLifecycle, serverDrain, stopCommandDrain);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
