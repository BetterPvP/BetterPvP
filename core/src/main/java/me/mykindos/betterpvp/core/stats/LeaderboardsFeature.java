package me.mykindos.betterpvp.core.stats;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.stats.command.LeaderboardCommand;

import java.util.Collection;
import java.util.List;

/**
 * The leaderboard command, which shows any leaderboard's top entries.
 */
public final class LeaderboardsFeature implements Feature {

    private final List<Command> commands;

    @Inject
    LeaderboardsFeature(LeaderboardCommand leaderboardCommand) {
        this.commands = List.of(leaderboardCommand);
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }
}
