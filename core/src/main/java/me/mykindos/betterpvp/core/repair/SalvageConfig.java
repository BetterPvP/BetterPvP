package me.mykindos.betterpvp.core.repair;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * What salvaging yields, from the {@code salvage} section of {@code config.yml}.
 */
@Value
public class SalvageConfig {

    /** Probability that a salvage yields the reinforcement of the next rarity tier instead of the item's own tier. */
    double tierUpgradeChance;
    /** Minimum yield, awarded when the item is fully broken (durability fraction = 0). */
    int minYield;
    /** Maximum durability-driven yield, awarded when the item is pristine (durability fraction = 1). Purity bonuses stack on top. */
    int maxYield;
    /** Extra reinforcements awarded for an attuned item of PITIFUL or FRAGILE purity. */
    int purityBonusLow;
    /** Extra reinforcements awarded for an attuned item of MODERATE or POLISHED purity. */
    int purityBonusMid;
    /** Extra reinforcements awarded for an attuned item of PRISTINE or PERFECT purity. */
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
