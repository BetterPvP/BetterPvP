package me.mykindos.betterpvp.clans.clans.protection;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Protection settings from the {@code protection} section of {@code config.yml}.
 */
@Value
public class ProtectionConfig {

    boolean preventNonSafeNonOwnTerritoryEntrance;

    public static ProtectionConfig read(ExtendedYamlConfiguration config) {
        return new ProtectionConfig(
                config.getOrSaveBoolean("protection.prevent-non-safe-non-own-territory-entrance", false));
    }

}
