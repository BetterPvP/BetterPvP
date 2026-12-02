package me.mykindos.betterpvp.clans.clans.listeners;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Clan energy from {@code config.yml}: whether it drains, when clans are warned, and how much an energy block gives.
 */
@Value
public class ClanEnergyConfig {

    boolean enabled;
    double warnLevel;
    int blockMinEnergy;
    int blockMaxEnergy;

    public static ClanEnergyConfig read(ExtendedYamlConfiguration config) {
        return new ClanEnergyConfig(
                config.getOrSaveBoolean("clans.energy.enabled", true),
                config.getOrSaveObject("clans.energy.energyWarnLevel", 30.0, Double.class),
                config.getOrSaveInt("fields.blocks.energy.minEnergy", 25),
                config.getOrSaveInt("fields.blocks.energy.maxEnergy", 50));
    }

}
