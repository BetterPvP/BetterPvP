package me.mykindos.betterpvp.clans.world.sailing;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Voyages: the ocean a crew sails across, and landfall at their destination.
 */
public final class SailingFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    SailingFeature(Ocean ocean, VoyageService voyageService) {
        this.listeners = List.of(ocean, voyageService);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
