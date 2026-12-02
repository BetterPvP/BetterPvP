package me.mykindos.betterpvp.core.framework.economy;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Whether a player drops coins when they die, and what share of them.
 */
@Value
public class CoinDropConfig {

    boolean dropCoinsOnDeath;
    double percentCoinsDroppedOnDeath;

    public static CoinDropConfig read(ExtendedYamlConfiguration config) {
        return new CoinDropConfig(
                config.getOrSaveBoolean("clans.coins.dropCoinsOnDeath", true),
                config.getOrSaveObject("clans.coins.percentCoinsDroppedOnDeath", 0.10, Double.class));
    }

}
