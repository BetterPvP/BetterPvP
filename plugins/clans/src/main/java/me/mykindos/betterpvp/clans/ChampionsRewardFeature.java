package me.mykindos.betterpvp.clans;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Rewards that Champions servers send for players on this server.
 */
public final class ChampionsRewardFeature extends BaseFeature {

    @Inject
    ChampionsRewardFeature(ChampionsClansRewardListener championsClansRewardListener) {
        listen(championsClansRewardListener);
    }

}
