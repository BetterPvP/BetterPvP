package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Crops in clan territory, which grow by the clan's farming level.
 */
public final class ClanFarmingFeature extends BaseFeature {

    @Inject
    ClanFarmingFeature(ClanFarmingListener clanFarmingListener) {
        listen(clanFarmingListener);
    }

}
