package me.mykindos.betterpvp.clans.clans.commands;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * How long a clan's name may be, from {@code config.yml}.
 */
@Value
public class ClanNameConfig {

    int minLength;
    int maxLength;

    public static ClanNameConfig read(ExtendedYamlConfiguration config) {
        return new ClanNameConfig(
                config.getOrSaveInt("command.clan.create.minCharactersInClanName", 3),
                config.getOrSaveInt("command.clan.create.maxCharactersInClanName", 13));
    }

}
