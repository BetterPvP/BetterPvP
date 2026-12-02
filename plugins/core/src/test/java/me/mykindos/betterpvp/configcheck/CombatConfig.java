package me.mykindos.betterpvp.configcheck;

import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * A typed config named like core's, for the config name check to find.
 */
public final class CombatConfig {

    public static CombatConfig read(ExtendedYamlConfiguration config) {
        return new CombatConfig();
    }
}
