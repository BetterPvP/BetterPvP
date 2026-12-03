package me.mykindos.betterpvp.core.effects;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * How long, in seconds, a protected player's dropped items stay reserved for them.
 */
@Value
public class ProtectionConfig {

    double reserveTime;

    public static ProtectionConfig read(ExtendedYamlConfiguration config) {
        return new ProtectionConfig(
                config.getOrSaveObject("protection.reserve-time", 10.0, Double.class));
    }

}
