package me.mykindos.betterpvp.clans.clans.pillage;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Pillage settings from {@code config.yml}: whether a pillaged clan is protected from losing more dominance, how long
 * that protection lasts, and how much pillage time a kill takes off.
 */
@Value
public class PillageConfig {

    boolean protection;
    int noDominanceCooldownHours;
    int timeRemovedOnKill;

    public static PillageConfig read(ExtendedYamlConfiguration config) {
        return new PillageConfig(
                config.getOrSaveBoolean("clans.pillage.protection", true),
                config.getOrSaveInt("clans.pillage.noDominanceCooldown", 4),
                config.getOrSaveInt("clans.pillage.timeRemovedOnKill", 0));
    }

}
