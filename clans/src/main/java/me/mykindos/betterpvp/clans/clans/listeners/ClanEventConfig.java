package me.mykindos.betterpvp.clans.clans.listeners;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Clan creation settings from {@code config.yml}: how high a core may sit and what a new clan starts with.
 */
@Value
public class ClanEventConfig {

    int maxCoreY;
    int defaultEnergy;
    int defaultPoints;

    public static ClanEventConfig read(ExtendedYamlConfiguration config) {
        return new ClanEventConfig(
                config.getOrSaveInt("clans.core.maxY", 125),
                config.getOrSaveInt("clans.clan.default.energy", 2400),
                config.getOrSaveInt("clans.clan.default.points", 0));
    }

}
