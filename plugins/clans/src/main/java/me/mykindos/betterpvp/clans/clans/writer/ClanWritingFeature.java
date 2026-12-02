package me.mykindos.betterpvp.clans.clans.writer;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Keeps this server's clans in step with the clans service: every few seconds the change feed looks for changes it
 * missed.
 */
public final class ClanWritingFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClanWritingFeature(ClanChangeWatch changeWatch) {
        this.listeners = List.of(changeWatch);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
