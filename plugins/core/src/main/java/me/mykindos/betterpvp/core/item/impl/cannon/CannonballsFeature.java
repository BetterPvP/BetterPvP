package me.mykindos.betterpvp.core.item.impl.cannon;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.item.impl.cannon.listener.CannonRideListener;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonConfig;

/**
 * Cannonballs and cannon rides. They work without ModelEngine, so a server without it still knows the ammo players
 * carry, and a ride in progress still ends cleanly.
 */
public final class CannonballsFeature extends BaseFeature {

    @Inject
    CannonballsFeature(CannonballItem cannonball, ClusterCannonballItem clusterCannonball,
                       CannonRideListener rides, CannonConfig config) {
        listen(rides);
        // Cannon settings, which the shells read too, re-read on reload whether or not cannons are drawn here.
        reload(config);
        provide().items(cannonball, clusterCannonball);
    }
}
