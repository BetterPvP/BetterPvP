package me.mykindos.betterpvp.game.framework.model.setting.hotbar;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * How many tokens a hotbar layout can spend, from {@code hotbar-layout-tokens} in {@code config.yml}.
 */
@Value
public class HotBarLayoutConfig {

    int tokens;

    public static HotBarLayoutConfig read(ExtendedYamlConfiguration config) {
        return new HotBarLayoutConfig(config.getOrSaveInt("hotbar-layout-tokens", 10));
    }

}
