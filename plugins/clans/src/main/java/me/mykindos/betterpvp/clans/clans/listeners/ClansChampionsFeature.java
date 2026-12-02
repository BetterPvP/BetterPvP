package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * With Champions installed, a player killed by another player drops clan energy shards.
 */
@PluginAdapter("Champions")
public final class ClansChampionsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClansChampionsFeature(ClansChampionsHook clansChampionsHook) {
        this.listeners = List.of(clansChampionsHook);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
