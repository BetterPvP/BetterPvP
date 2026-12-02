package me.mykindos.betterpvp.core.framework.release;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Passing on the releases the admin console and pack server record in Postgres, from whichever server holds that
 * duty, to the rest of the network.
 */
public final class ReleaseWatchFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ReleaseWatchFeature(ReleaseWatch releaseWatch) {
        this.listeners = List.of(releaseWatch);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
