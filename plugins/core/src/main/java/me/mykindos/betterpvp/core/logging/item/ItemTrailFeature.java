package me.mykindos.betterpvp.core.logging.item;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * Stores the unique-item trail every few seconds, and what is left of it when the server stops.
 */
public final class ItemTrailFeature implements Feature {

    private final ItemTrail trail;

    @Inject
    ItemTrailFeature(ItemTrail trail) {
        this.trail = trail;
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(trail);
    }

    @Override
    public void disable() {
        trail.flush();
    }
}
