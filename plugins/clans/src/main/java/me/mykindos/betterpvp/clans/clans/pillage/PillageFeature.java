package me.mykindos.betterpvp.clans.clans.pillage;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Pillages: the fight itself, its boss bar, and the stats it records.
 */
public final class PillageFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    PillageFeature(PillageListener pillageListener,
                   PillageBossBarListener pillageBossBarListener,
                   PillageStatsListener pillageStatsListener) {
        this.listeners = List.of(pillageListener, pillageBossBarListener, pillageStatsListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
