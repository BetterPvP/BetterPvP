package me.mykindos.betterpvp.champions.combat;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Arrow, crossbow and fall damage settings from the {@code combat} and {@code damage} sections of {@code config.yml}.
 */
@Value
public class ChampionsCombatConfig {

    boolean critArrows;
    double arrowBaseDamage;
    boolean crossbowsDisabled;
    boolean crossbowCooldownEnabled;
    double crossbowCooldownSeconds;
    double fallDamageMultiplier;

    public static ChampionsCombatConfig read(ExtendedYamlConfiguration config) {
        return new ChampionsCombatConfig(
                config.getOrSaveBoolean("combat.crit-arrows", false),
                config.getOrSaveDouble("combat.arrow-base-damage", 6.0),
                config.getOrSaveBoolean("combat.crossbow.disabled", false),
                config.getOrSaveBoolean("combat.crossbow.cooldownEnabled", true),
                config.getOrSaveDouble("combat.crossbow.cooldownDuration", 1.5),
                config.getOrSaveDouble("damage.multiplier.fall", 0.8));
    }

}
