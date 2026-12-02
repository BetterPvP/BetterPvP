package me.mykindos.betterpvp.core.world.excursion;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Excursions: sending players to a server for a trip, such as a dungeon, and bringing them back.
 */
public final class ExcursionsFeature implements Feature {

    private final NetworkExcursions excursions;

    @Inject
    ExcursionsFeature(NetworkExcursions excursions) {
        this.excursions = excursions;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(excursions);
    }
}
