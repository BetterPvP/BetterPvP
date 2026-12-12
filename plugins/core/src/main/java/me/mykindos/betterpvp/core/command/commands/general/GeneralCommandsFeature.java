package me.mykindos.betterpvp.core.command.commands.general;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * General commands: messages and replies, ignoring, messaging staff with /admin, the online list, the daily reward,
 * the Discord link, spawn, /kill, ping, play time, and showing effects and items.
 */
public final class GeneralCommandsFeature extends BaseFeature {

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
        command(dailyCommand, discordCommand, ignoreCommand, killCommand, listCommand, messageCommand,
                pingCommand, playTimeCommand, playerAdminCommand, replyCommand, showEffectsCommand, showItemCommand,
                spawnCommand);
    }
}
