package me.mykindos.betterpvp.game.command;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * {@code /game}, {@code /spectate} and the spectator and team chat commands.
 */
public final class CommandsFeature implements Feature {

    private final List<Command> commands;

    @Inject
    CommandsFeature(GameCommand gameCommand,
            SpectateCommand spectateCommand,
            SpectatorChatCommand spectatorChatCommand,
            TeamChatCommand teamChatCommand) {
        this.commands = List.of(gameCommand, spectateCommand, spectatorChatCommand, teamChatCommand);
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

}
