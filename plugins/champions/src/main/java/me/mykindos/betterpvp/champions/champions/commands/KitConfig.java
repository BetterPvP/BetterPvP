package me.mykindos.betterpvp.champions.champions.commands;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Whether {@code /kit} has a cooldown and how long it is, from {@code command.kit} in {@code config.yml}.
 */
@Value
public class KitConfig {

    boolean cooldownEnabled;
    double cooldownMinutes;

    public static KitConfig read(ExtendedYamlConfiguration config) {
        return new KitConfig(
                config.getOrSaveBoolean("command.kit.kitCooldown", true),
                config.getOrSaveObject("command.kit.kitCooldownMinutes", 60.0, Double.class));
    }

}
