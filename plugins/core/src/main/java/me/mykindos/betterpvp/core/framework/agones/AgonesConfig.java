package me.mykindos.betterpvp.core.framework.agones;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * How many camps a camp server holds, and how long a draining server waits and counts down.
 */
@Value
public class AgonesConfig {

    int campSlots;
    int drainSeconds;
    int drainCountdownSeconds;

    public static AgonesConfig read(ExtendedYamlConfiguration config) {
        return new AgonesConfig(
                config.getOrSaveInt("core.agones.campSlots", 6),
                config.getOrSaveInt("core.agones.drainSeconds", 30),
                config.getOrSaveInt("core.agones.drainCountdownSeconds", 120));
    }

}
