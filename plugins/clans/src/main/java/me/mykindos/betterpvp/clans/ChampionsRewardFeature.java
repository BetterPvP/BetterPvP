package me.mykindos.betterpvp.clans;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Rewards that Champions servers send for players on this server.
 */
public final class ChampionsRewardFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ChampionsRewardFeature(ChampionsClansRewardListener championsClansRewardListener) {
        this.listeners = List.of(championsClansRewardListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
