package me.mykindos.betterpvp.progression.profession.fishing;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * How long a cast waits for a bite, in seconds, from the {@code fishing} section of {@code config.yml}.
 */
@Value
public class FishingConfig {

    double minWaitSeconds;
    double maxWaitSeconds;

    public static FishingConfig read(ExtendedYamlConfiguration config) {
        return new FishingConfig(
                config.getOrSaveObject("fishing.minWaitTime", 5.0, Double.class),
                config.getOrSaveObject("fishing.maxWaitTime", 20.0, Double.class));
    }

}
