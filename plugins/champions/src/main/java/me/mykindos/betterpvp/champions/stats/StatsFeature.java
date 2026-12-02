package me.mykindos.betterpvp.champions.stats;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.stats.command.CombatCommand;
import me.mykindos.betterpvp.champions.stats.impl.ChampionsCombatLeaderboard;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.stats.Leaderboard;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Champions combat stats, the {@code /combat} command and the combat leaderboard.
 */
public final class StatsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;
    private final List<Leaderboard<?, ?>> leaderboards;

    @Inject
    StatsFeature(ChampionsStatsListener championsStatsListener,
            CombatCommand combatCommand,
            ChampionsCombatLeaderboard championsCombatLeaderboard) {
        this.listeners = List.of(championsStatsListener);
        this.commands = List.of(combatCommand);
        this.leaderboards = List.of(championsCombatLeaderboard);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder()
                .leaderboards(leaderboards.toArray(Leaderboard[]::new))
                .build();
    }

}
