package me.mykindos.betterpvp.core.command.commands.general;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * General commands: messages and replies, ignoring, messaging staff with /admin, the online list, the daily reward,
 * the Discord link, spawn, /kill, ping, play time, and showing effects and items.
 */
public final class GeneralCommandsFeature implements Feature {

    private final List<Command> commands;

    @Inject
    GeneralCommandsFeature(DailyCommand dailyCommand,
            DiscordCommand discordCommand,
            IgnoreCommand ignoreCommand,
            KillCommand killCommand,
            ListCommand listCommand,
            MessageCommand messageCommand,
            PingCommand pingCommand,
            PlayTimeCommand playTimeCommand,
            PlayerAdminCommand playerAdminCommand,
            ReplyCommand replyCommand,
            ShowEffectsCommand showEffectsCommand,
            ShowItemCommand showItemCommand,
            SpawnCommand spawnCommand) {
        this.commands = List.of(dailyCommand, discordCommand, ignoreCommand, killCommand, listCommand, messageCommand,
                pingCommand, playTimeCommand, playerAdminCommand, replyCommand, showEffectsCommand, showItemCommand,
                spawnCommand);
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }
}
