package me.mykindos.betterpvp.core.world;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Whether hunger and weather run, and how long an excursion party gathers before it leaves.
 */
@Value
public class WorldConfig {

    boolean hungerEnabled;
    boolean weatherEnabled;
    int excursionGatherSeconds;

    public static WorldConfig read(ExtendedYamlConfiguration config) {
        return new WorldConfig(
                config.getOrSaveBoolean("hunger.enabled", false),
                config.getOrSaveBoolean("weather.enabled", false),
                config.getOrSaveObject("core.excursion.gatherSeconds", 20, Integer.class));
    }

}
