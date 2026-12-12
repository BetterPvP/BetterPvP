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
                config.getOrSaveDouble("salvage.tierUpgradeChance", 0.20),
                config.getOrSaveInt("salvage.minYield", 1),
                config.getOrSaveInt("salvage.maxYield", 3),
                config.getOrSaveInt("salvage.purityBonus.low", 0),
                config.getOrSaveInt("salvage.purityBonus.mid", 1),
                config.getOrSaveInt("salvage.purityBonus.high", 2));
    }

}
