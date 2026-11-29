package me.mykindos.betterpvp.core.resourcepack;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Which resource pack server and channel players get packs from, and whether they get one at all.
 */
@Value
public class ResourcePackConfig {

    String server;
    boolean enabled;
    String channel;

    public static ResourcePackConfig read(ExtendedYamlConfiguration config) {
        return new ResourcePackConfig(
                config.getOrSaveString("core.resourcepack.server", "https://packs.brauw.dev"),
                config.getOrSaveBoolean("core.resourcepack.enabled", true),
                config.getOrSaveString("core.resourcepack.channel", "staging"));
    }

}
