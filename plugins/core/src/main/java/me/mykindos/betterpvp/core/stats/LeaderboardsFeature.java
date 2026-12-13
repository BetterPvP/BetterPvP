package me.mykindos.betterpvp.core.stats;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.stats.command.LeaderboardCommand;

/**
 * The leaderboard command, which shows any leaderboard's top entries.
 */
public final class LeaderboardsFeature extends BaseFeature {

    @Inject
    LeaderboardsFeature(LeaderboardCommand leaderboardCommand) {
        command(leaderboardCommand);
    }
}
