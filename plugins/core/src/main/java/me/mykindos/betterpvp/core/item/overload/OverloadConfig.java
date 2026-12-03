package me.mykindos.betterpvp.core.item.overload;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * When carrying too many powerful items overloads a player, and how the overload grows, fades and is shown.
 */
@Value
public class OverloadConfig {

    boolean enabled;
    int cap;
    double speedReductionPerLevel;
    int maxLevel;
    double riseSecondsPerLevel;
    double fallSecondsPerLevel;
    String rarityThreshold;
    boolean countArmor;
    boolean countInventory;
    boolean warnMessage;
    boolean actionBar;

    public static OverloadConfig read(ExtendedYamlConfiguration config) {
        return new OverloadConfig(
                config.getOrSaveBoolean("core.overload.enabled", true),
                config.getOrSaveObject("core.overload.cap", 3, Integer.class),
                config.getOrSaveObject("core.overload.speed-reduction-per-level", 0.10, Double.class),
                config.getOrSaveObject("core.overload.max-level", 6, Integer.class),
                config.getOrSaveObject("core.overload.rise-seconds-per-level", 1.0, Double.class),
                config.getOrSaveObject("core.overload.fall-seconds-per-level", 0.0, Double.class),
                config.getOrSaveString("core.overload.rarity-threshold", "LEGENDARY"),
                config.getOrSaveBoolean("core.overload.count-armor", false),
                config.getOrSaveBoolean("core.overload.count-inventory", false),
                config.getOrSaveBoolean("core.overload.warn-message", true),
                config.getOrSaveBoolean("core.overload.actionbar", true));
    }

}
