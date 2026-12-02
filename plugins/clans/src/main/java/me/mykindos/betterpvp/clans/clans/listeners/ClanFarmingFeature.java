package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Crops in clan territory, which grow by the clan's farming level.
 */
public final class ClanFarmingFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClanFarmingFeature(ClanFarmingListener clanFarmingListener) {
        this.listeners = List.of(clanFarmingListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
