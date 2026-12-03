package me.mykindos.betterpvp.clans.clans.listeners;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * The clan core crystal from {@code config.yml}: whether it shows, and its health.
 */
@Value
public class CoreCrystalConfig {

    boolean enabled;
    double health;

    public static CoreCrystalConfig read(ExtendedYamlConfiguration config) {
        return new CoreCrystalConfig(
                config.getOrSaveBoolean("clans.core.crystal-enabled", true),
                config.getOrSaveObject("clans.core.crystal-health", 200.0, Double.class));
    }

}
