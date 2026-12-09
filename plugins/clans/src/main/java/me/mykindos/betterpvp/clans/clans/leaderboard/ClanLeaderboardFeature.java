package me.mykindos.betterpvp.clans.clans.leaderboard;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The clan leaderboard.
 */
public final class ClanLeaderboardFeature extends BaseFeature {

    @Inject
    ClanLeaderboardFeature(ClanLeaderboard leaderboard) {
        provide().leaderboards(leaderboard);
    }

}
