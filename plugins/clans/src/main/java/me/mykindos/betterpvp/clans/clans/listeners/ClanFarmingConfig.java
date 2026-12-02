package me.mykindos.betterpvp.clans.clans.listeners;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Farming in clan territory from {@code config.yml}: the height farms work from and whether crops grow while the clan is offline.
 */
@Value
public class ClanFarmingConfig {

    int baseY;
    int baseLevels;
    boolean offlineGrowing;

    public static ClanFarmingConfig read(ExtendedYamlConfiguration config) {
        return new ClanFarmingConfig(
                config.getOrSaveInt("clans.farming.baseY", 60),
                config.getOrSaveInt("clans.farming.baseFarmingLevels", 5),
                config.getOrSaveBoolean("clans.farming.allowOfflineGrowing", false));
    }

}
