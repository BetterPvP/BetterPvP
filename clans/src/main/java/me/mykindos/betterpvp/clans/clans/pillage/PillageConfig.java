package me.mykindos.betterpvp.clans.clans.pillage;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Pillage settings from the {@code clans.pillage} section of {@code config.yml}.
 */
@Value
public class PillageConfig {

    boolean protection;

    public static PillageConfig read(ExtendedYamlConfiguration config) {
        return new PillageConfig(config.getOrSaveBoolean("clans.pillage.protection", true));
    }

}
