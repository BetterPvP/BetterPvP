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
                config.getOrSaveInt("server.maxPlayers", 100),
                config.getOrSaveString("core.pepper", ""),
                config.getOrSaveInt("gamer.default.coins", 5000),
                config.getOrSaveInt("gamer.default.fragments", 0),
                config.getOrSaveDouble("gamer.default.pvpprotection", 3600.0),
                config.getOrSaveString("tab.shop", "shop.betterpvp.net"));
    }

}
