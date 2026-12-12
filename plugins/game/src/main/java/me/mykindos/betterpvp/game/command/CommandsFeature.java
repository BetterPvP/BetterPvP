package me.mykindos.betterpvp.game.command;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * {@code /game}, {@code /spectate} and the spectator and team chat commands.
 */
public final class CommandsFeature extends BaseFeature {

    @Inject
    CommandsFeature(GameCommand gameCommand,
            SpectateCommand spectateCommand,
            SpectatorChatCommand spectatorChatCommand,
            TeamChatCommand teamChatCommand) {
        command(gameCommand, spectateCommand, spectatorChatCommand, teamChatCommand);
    }

}
