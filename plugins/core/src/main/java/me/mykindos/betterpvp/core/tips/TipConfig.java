package me.mykindos.betterpvp.core.tips;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * How often players are shown a tip, in seconds.
 */
@Value
public class TipConfig {

    double timeBetweenTips;

    public static TipConfig read(ExtendedYamlConfiguration config) {
        return new TipConfig(
                config.getOrSaveObject("core.tips.timeBetweenTips", 150.0, Double.class));
    }

}
