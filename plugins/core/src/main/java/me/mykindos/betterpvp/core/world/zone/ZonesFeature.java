package me.mykindos.betterpvp.core.world.zone;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.world.zone.discovery.ZoneDiscoveryListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Zones: tracking who is in which zone, what may be done there, and first-visit discoveries.
 */
public final class ZonesFeature implements Feature {

    private final ZoneListener zoneListener;
    private final ZoneInteractionListener interactionListener;
    private final ZoneDiscoveryListener discoveryListener;

    @Inject
    ZonesFeature(ZoneListener zoneListener, ZoneInteractionListener interactionListener,
                 ZoneDiscoveryListener discoveryListener) {
        this.zoneListener = zoneListener;
        this.interactionListener = interactionListener;
        this.discoveryListener = discoveryListener;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(zoneListener, interactionListener, discoveryListener);
    }
}
