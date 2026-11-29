package me.mykindos.betterpvp.core.item.impl.interaction;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * The tree feller's cooldown, in seconds, and how many logs it fells at most.
 */
@Value
public class TreeFellerConfig {

    double cooldown;
    int maxBlocks;

    public static TreeFellerConfig read(ExtendedYamlConfiguration config) {
        return new TreeFellerConfig(
                config.getOrSaveObject("items.treeFeller.cooldown", 20.0, Double.class),
                config.getOrSaveObject("items.treeFeller.maxBlocks", 35, Integer.class));
    }

}
