package me.mykindos.betterpvp.core.client;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * How clients join and are recorded: player limits, identity hashing, stats, achievements and a new gamer's starting values.
 */
@Value
public class ClientConfig {

    boolean achievementsEnabled;
    boolean statsEnabled;
    boolean unlimitedPlayers;
    int maxPlayers;
    String pepper;
    int defaultCoins;
    int defaultFragments;
    double defaultPvPProtection;
    String shop;

    public static ClientConfig read(ExtendedYamlConfiguration config) {
        return new ClientConfig(
                config.getOrSaveBoolean("achievements.enabled", true),
                config.getOrSaveBoolean("stats.enabled", true),
                config.getOrSaveBoolean("server.unlimitedPlayers", false),
                config.getOrSaveObject("server.maxPlayers", 100, Integer.class),
                config.getOrSaveString("core.pepper", ""),
                config.getOrSaveObject("gamer.default.coins", 5000, Integer.class),
                config.getOrSaveObject("gamer.default.fragments", 0, Integer.class),
                config.getOrSaveObject("gamer.default.pvpprotection", 3600.0, Double.class),
                config.getOrSaveString("tab.shop", "shop.betterpvp.net"));
    }

}
