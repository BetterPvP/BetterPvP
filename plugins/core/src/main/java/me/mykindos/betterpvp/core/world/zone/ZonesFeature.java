package me.mykindos.betterpvp.core.world.zone;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.world.zone.discovery.ZoneDiscoveryListener;

/**
 * Zones: tracking who is in which zone, what may be done there, and first-visit discoveries.
 */
public final class ZonesFeature extends BaseFeature {

    @Inject
    ZonesFeature(ZoneListener zoneListener, ZoneInteractionListener interactionListener,
                 ZoneDiscoveryListener discoveryListener) {
        listen(zoneListener, interactionListener, discoveryListener);
    }
}
