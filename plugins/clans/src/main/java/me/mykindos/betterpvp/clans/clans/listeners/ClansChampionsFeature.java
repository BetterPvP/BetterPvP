package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * With Champions installed, a player killed by another player drops clan energy shards.
 */
@PluginAdapter("Champions")
public final class ClansChampionsFeature extends BaseFeature {

    @Inject
    ClansChampionsFeature(ClansChampionsHook clansChampionsHook) {
        listen(clansChampionsHook);
    }

}
