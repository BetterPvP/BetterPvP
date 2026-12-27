package me.mykindos.betterpvp.core.command.commands.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.config.Config;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Sends the Discord invite as a clickable link.
 */
@Singleton
public class DiscordCommand extends BrigadierCommand {

    @Inject
    @Config(path = "discord.invite", defaultValue = "https://discord.gg/betterpvp")
    private String discordInvite;

    @Inject
    public DiscordCommand(ClientManager clientManager) {
        super(clientManager, "discord", "core.command.discord.description");
        anySender(input -> UtilMessage.message(input.sender(), "core.prefix.command", "core.command.discord.message",
                Translations.component("core.command.discord.message.click")
                        .color(NamedTextColor.YELLOW)
                        .clickEvent(ClickEvent.openUrl(discordInvite))));
    }
}
