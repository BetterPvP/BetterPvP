package me.mykindos.betterpvp.clans.world.generic;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;

/**
 * Whether nights pass quickly, and in which world, from the {@code server.world} section of {@code config.yml}.
 */
@Value
public class DayNightConfig {

    String mainWorld;
    boolean fastNight;

    public static DayNightConfig read(ExtendedYamlConfiguration config) {
        return new DayNightConfig(
                config.getOrSaveString("server.world.mainWorld", BPvPWorld.MAIN_WORLD_NAME),
                config.getOrSaveBoolean("server.world.fastNightCycle", true));
    }

}
