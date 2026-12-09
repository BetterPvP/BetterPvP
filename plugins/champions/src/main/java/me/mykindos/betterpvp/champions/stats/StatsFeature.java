package me.mykindos.betterpvp.champions.stats;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.stats.command.CombatCommand;
import me.mykindos.betterpvp.champions.stats.impl.ChampionsCombatLeaderboard;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Champions combat stats, the {@code /combat} command and the combat leaderboard.
 */
public final class StatsFeature extends BaseFeature {

    @Inject
    StatsFeature(ChampionsStatsListener championsStatsListener,
            CombatCommand combatCommand,
            ChampionsCombatLeaderboard championsCombatLeaderboard) {
        listen(championsStatsListener);
        command(combatCommand);
        provide().leaderboards(championsCombatLeaderboard);
    }

}
