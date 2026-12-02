package me.mykindos.betterpvp.progression.profession.fishing;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Fishing numbers from the {@code fishing} section of {@code config.yml}: how long a cast waits for a bite, in
 * seconds, and the experience each pound of fish gives.
 */
@Value
public class FishingConfig {

    double minWaitSeconds;
    double maxWaitSeconds;
    double xpPerPound;

    public static FishingConfig read(ExtendedYamlConfiguration config) {
        return new FishingConfig(
                config.getOrSaveObject("fishing.minWaitTime", 5.0, Double.class),
                config.getOrSaveObject("fishing.maxWaitTime", 20.0, Double.class),
                config.getOrSaveObject("fishing.xpPerPound", 0.10, Double.class));
    }

}
