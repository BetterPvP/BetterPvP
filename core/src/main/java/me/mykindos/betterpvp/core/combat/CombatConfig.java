package me.mykindos.betterpvp.core.combat;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

import java.util.List;

/**
 * How melee combat, combat logging and MythicMobs indicators behave, from {@code config.yml}.
 */
@Value
public class CombatConfig {

    boolean attackCooldownEnabled;
    boolean criticalHitsEnabled;
    boolean showKillerHealth;
    double hitboxExpansion;
    double hitboxCooldown;
    boolean combatLogEnabled;
    List<String> valuableItems;
    boolean damageIndicatorsEnabled;
    double damageIndicatorScale;
    double damageIndicatorDuration;
    boolean healthBarsEnabled;

    public static CombatConfig read(ExtendedYamlConfiguration config) {
        return new CombatConfig(
                config.getOrSaveBoolean("pvp.attackCooldown.enabled", true),
                config.getOrSaveBoolean("pvp.criticalHits.enabled", true),
                config.getOrSaveBoolean("pvp.showKillerHealth", false),
                config.getOrSaveObject("pvp.hitboxExpansion", 0.1, Double.class),
                config.getOrSaveObject("pvp.hitboxCooldown", 0.1, Double.class),
                config.getOrSaveBoolean("combatlog.enabled", true),
                config.getOrSaveObject("combatlog.valuable-items", List.of("TNT"), List.class).stream().map(String::valueOf).toList(),
                config.getOrSaveBoolean("pvp.mythic-damage-indicators.enabled", true),
                config.getOrSaveObject("pvp.mythic-damage-indicators.scale", 1.1, Double.class),
                config.getOrSaveObject("pvp.mythic-damage-indicators.duration", 1.5, Double.class),
                config.getOrSaveBoolean("pvp.mythic-health-bars.enabled", true));
    }

}
