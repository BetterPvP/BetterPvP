package me.mykindos.betterpvp.core.repair;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * What salvaging yields, from the {@code salvage} section of {@code config.yml}.
 */
@Value
public class SalvageConfig {

    double tierUpgradeChance;
    int minYield;
    int maxYield;
    int purityBonusLow;
    int purityBonusMid;
    int purityBonusHigh;

    public static SalvageConfig read(ExtendedYamlConfiguration config) {
        return new SalvageConfig(
                config.getOrSaveObject("salvage.tierUpgradeChance", 0.20, Double.class),
                config.getOrSaveObject("salvage.minYield", 1, Integer.class),
                config.getOrSaveObject("salvage.maxYield", 3, Integer.class),
                config.getOrSaveObject("salvage.purityBonus.low", 0, Integer.class),
                config.getOrSaveObject("salvage.purityBonus.mid", 1, Integer.class),
                config.getOrSaveObject("salvage.purityBonus.high", 2, Integer.class));
    }

}
