package me.mykindos.betterpvp.game.framework.listener.state;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Where finished games are posted, from {@code webhook.game-results} in {@code config.yml}. Blank posts nothing.
 */
@Value
public class GameResultsConfig {

    String webhook;

    public static GameResultsConfig read(ExtendedYamlConfiguration config) {
        return new GameResultsConfig(config.getOrSaveString("webhook.game-results", ""));
    }

}
