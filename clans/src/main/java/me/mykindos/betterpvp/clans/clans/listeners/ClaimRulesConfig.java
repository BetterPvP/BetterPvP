package me.mykindos.betterpvp.clans.clans.listeners;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Rules inside claimed land from {@code config.yml}: gravity blocks, bubble columns, and pillage protection.
 */
@Value
public class ClaimRulesConfig {

    boolean allowGravityBlocks;
    boolean allowBubbleColumns;
    double containerBreakCooldown;
    boolean pillageProtection;

    public static ClaimRulesConfig read(ExtendedYamlConfiguration config) {
        return new ClaimRulesConfig(
                config.getOrSaveBoolean("clans.claims.allow-gravity-blocks", true),
                config.getOrSaveBoolean("clans.claims.allow-bubble-columns", false),
                config.getOrSaveObject("clans.pillage.container-break-cooldown", 30.0, Double.class),
                config.getOrSaveBoolean("clans.pillage.protection", true));
    }

}
