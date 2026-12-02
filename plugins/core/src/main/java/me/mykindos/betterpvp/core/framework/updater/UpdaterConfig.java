package me.mykindos.betterpvp.core.framework.updater;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Whether update events that fell behind may run more than once to catch up.
 */
@Value
public class UpdaterConfig {

    boolean allowRollover;

    public static UpdaterConfig read(ExtendedYamlConfiguration config) {
        return new UpdaterConfig(
                config.getOrSaveBoolean("update-event.allow-rollover", false));
    }

}
