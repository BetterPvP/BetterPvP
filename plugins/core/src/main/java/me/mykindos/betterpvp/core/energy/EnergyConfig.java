package me.mykindos.betterpvp.core.energy;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Energy pool and regeneration numbers from the {@code energy} section of {@code config.yml}.
 */
@Value
public class EnergyConfig {

    boolean nerfEnergyRegen;
    double consumptionRegenDelay;
    double maxEnergy;
    double energyPerSecond;
    double nerfedEnergyPerSecond;

    public static EnergyConfig read(ExtendedYamlConfiguration config) {
        return new EnergyConfig(
                config.getOrSaveBoolean("energy.nerf-energy-regen", false),
                config.getOrSaveObject("energy.consumption-regen-delay", 0.5, Double.class),
                config.getOrSaveObject("energy.max-energy", 150.0, Double.class),
                config.getOrSaveObject("energy.energy-per-second", 15.0, Double.class),
                config.getOrSaveObject("energy.energy-per-tick-nerfed", 8.0, Double.class));
    }

}
