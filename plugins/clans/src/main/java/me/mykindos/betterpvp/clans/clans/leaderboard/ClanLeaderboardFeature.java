package me.mykindos.betterpvp.clans.clans.leaderboard;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;

/**
 * The clan leaderboard.
 */
public final class ClanLeaderboardFeature implements Feature {

    private final ClanLeaderboard leaderboard;

    @Inject
    ClanLeaderboardFeature(ClanLeaderboard leaderboard) {
        this.leaderboard = leaderboard;
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().leaderboards(leaderboard).build();
    }

}
