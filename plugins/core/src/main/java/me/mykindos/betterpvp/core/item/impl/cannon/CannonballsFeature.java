package me.mykindos.betterpvp.core.item.impl.cannon;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.impl.cannon.listener.CannonRideListener;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonConfig;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Cannonballs and cannon rides. They work without ModelEngine, so a server without it still knows the ammo players
 * carry, and a ride in progress still ends cleanly.
 */
public final class CannonballsFeature implements Feature {

    private final CannonballItem cannonball;
    private final ClusterCannonballItem clusterCannonball;
    private final List<Listener> listeners;
    private final CannonConfig config;

    @Inject
    CannonballsFeature(CannonballItem cannonball, ClusterCannonballItem clusterCannonball,
                       CannonRideListener rides, CannonConfig config) {
        this.cannonball = cannonball;
        this.clusterCannonball = clusterCannonball;
        this.listeners = List.of(rides);
        this.config = config;
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    /** Cannon settings, which the shells read too, re-read on reload whether or not cannons are drawn here. */
    @Override
    public Collection<Reloadable> reloadables() {
        return List.of(config);
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().items(cannonball, clusterCannonball).build();
    }
}
