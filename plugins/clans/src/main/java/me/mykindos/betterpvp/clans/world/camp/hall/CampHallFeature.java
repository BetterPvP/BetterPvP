package me.mykindos.betterpvp.clans.world.camp.hall;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The Great Hall's steward and the notices and morale pages it shows.
 */
public final class CampHallFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    CampHallFeature(Steward steward, SettlerNotices settlerNotices, MoraleUpgradePages moraleUpgradePages) {
        this.listeners = List.of(steward, settlerNotices, moraleUpgradePages);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
