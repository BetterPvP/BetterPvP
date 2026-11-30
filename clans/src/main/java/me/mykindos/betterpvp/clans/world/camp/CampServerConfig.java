package me.mykindos.betterpvp.clans.world.camp;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Camp server settings from {@code config.yml}: how big a clan is, how many visitors a camp has room for, and where
 * camp skins are kept.
 */
@Value
public class CampServerConfig {

    int clanSize;
    int visitors;
    String skinFolder;

    public static CampServerConfig read(ExtendedYamlConfiguration config) {
        return new CampServerConfig(
                config.getOrSaveInt("clans.members.max", 8),
                config.getOrSaveInt("clans.camp.visitors", 4),
                config.getOrSaveString("clans.camp.skins", "templates/camps/"));
    }

}
