package me.mykindos.betterpvp.core.discord;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * The Discord webhooks that exceptions and chat are posted to. An empty webhook posts nothing.
 */
@Value
public class DiscordConfig {

    String exceptionWebhook;
    String chatWebhook;

    public static DiscordConfig read(ExtendedYamlConfiguration config) {
        return new DiscordConfig(
                config.getOrSaveString("core.exceptions.discord-webhook", ""),
                config.getOrSaveString("discord.chatWebhook", ""));
    }

}
