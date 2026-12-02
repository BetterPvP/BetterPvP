package me.mykindos.betterpvp.scopecheck;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * A feature that registers an unscoped listener, for the scope check to find.
 */
public final class ScopeCheckFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ScopeCheckFeature(UnscopedListener listener) {
        this.listeners = List.of(listener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
