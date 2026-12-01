package me.mykindos.betterpvp.core.item.impl.cannon;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.impl.cannon.listener.CannonRideListener;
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

    @Inject
    CannonballsFeature(CannonballItem cannonball, ClusterCannonballItem clusterCannonball,
                       CannonRideListener rides) {
        this.cannonball = cannonball;
        this.clusterCannonball = clusterCannonball;
        this.listeners = List.of(rides);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().items(cannonball, clusterCannonball).build();
    }
}
