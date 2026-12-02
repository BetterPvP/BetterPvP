package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Clan energy: it drains over time, clans are warned when it runs low, and energy blocks top it up.
 */
public final class ClanEnergyFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClanEnergyFeature(ClanEnergyListener clanEnergyListener) {
        this.listeners = List.of(clanEnergyListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
