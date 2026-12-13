package me.mykindos.betterpvp.clans.world.discovery;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Open-sea expeditions: a crew's run across the sea, its hazards, sightings and wind.
 */
public final class DiscoveryFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    DiscoveryFeature(ExpeditionService expeditionService) {
        this.listeners = List.of(expeditionService);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
