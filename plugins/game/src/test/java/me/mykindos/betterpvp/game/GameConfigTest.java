package me.mykindos.betterpvp.game;

import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.game.framework.listener.state.GameResultsConfig;
import me.mykindos.betterpvp.game.framework.model.setting.hotbar.HotBarLayoutConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GameConfigTest {

    @Test
    void defaultsLandInAFileThatLacksThem() {
        final ExtendedYamlConfiguration file = new ExtendedYamlConfiguration();

        assertEquals(new GameResultsConfig(""), GameResultsConfig.read(file));
        assertEquals(new HotBarLayoutConfig(10), HotBarLayoutConfig.read(file));
        assertEquals("", file.getString("webhook.game-results"));
        assertEquals(10, file.getInt("hotbar-layout-tokens"));
    }

    @Test
    void valuesComeFromTheExistingKeys() {
        final ExtendedYamlConfiguration file = new ExtendedYamlConfiguration();
        file.set("webhook.game-results", "https://example.invalid/hook");
        file.set("hotbar-layout-tokens", 14);

        assertEquals("https://example.invalid/hook", GameResultsConfig.read(file).getWebhook());
        assertEquals(14, HotBarLayoutConfig.read(file).getTokens());
    }
}
