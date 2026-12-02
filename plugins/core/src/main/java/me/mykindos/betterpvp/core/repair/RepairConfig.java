package me.mykindos.betterpvp.core.repair;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * How anvil repairs work, from the {@code repair} section of {@code config.yml}.
 */
@Value
public class RepairConfig {

    int requiredSwings;
    int lifetimeMultiplier;
    /** Durability restored per repair execution, as a fraction of the item's max durability. */
    double baseFraction;
    /** Reinforcements consumed per repair execution per purity order (level + 1). */
    int reinforcementsPerPurityOrder;

    public static RepairConfig read(ExtendedYamlConfiguration config) {
        return new RepairConfig(
                config.getOrSaveObject("repair.requiredSwings", 3, Integer.class),
                config.getOrSaveObject("repair.lifetimeMultiplier", 3, Integer.class),
                config.getOrSaveObject("repair.baseFraction", 0.10, Double.class),
                config.getOrSaveObject("repair.reinforcementsPerPurityOrder", 3, Integer.class));
    }

}
