package me.mykindos.betterpvp.core.exceptions;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Reporting server errors to Discord.
 */
public final class ExceptionReportsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ExceptionReportsFeature(ExceptionListener exceptionListener) {
        this.listeners = List.of(exceptionListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
