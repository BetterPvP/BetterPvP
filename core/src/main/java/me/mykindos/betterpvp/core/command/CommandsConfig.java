package me.mykindos.betterpvp.core.command;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Settings of the general player commands: {@code /daily}, {@code /discord} and {@code /ping}.
 */
@Value
public class CommandsConfig {

    int dailyCoins;
    String discordInvite;
    boolean onlyStaffSeeOthersPing;

    public static CommandsConfig read(ExtendedYamlConfiguration config) {
        return new CommandsConfig(
                config.getOrSaveObject("daily.coinsAmount", 5000, Integer.class),
                config.getOrSaveString("discord.invite", "https://discord.gg/betterpvp"),
                config.getOrSaveBoolean("ping.onlyStaffCanSeeOthers", true));
    }

}
