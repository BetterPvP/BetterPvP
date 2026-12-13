package me.mykindos.betterpvp.clans.clans.map;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Map settings from the {@code clans.map} section of {@code config.yml}.
 */
@Value
public class MapConfig {

    boolean enabled;
    int updateInterval;
    String background;
    String unknownColor;
    boolean playerCaptions;
    boolean deathLandmarks;
    int maxMapDistance;
    int maxProcess;

    public static MapConfig read(ExtendedYamlConfiguration config) {
        return new MapConfig(
                config.getOrSaveBoolean("clans.map.enabled", true),
                config.getOrSaveInt("clans.map.update-interval", 1),
                config.getOrSaveString("clans.map.background", "CASCADE"),
                config.getOrSaveString("clans.map.unknownColor", "#3a6a9a"),
                config.getOrSaveBoolean("clans.map.player-captions", true),
                config.getOrSaveBoolean("clans.map.landmarks.death", true),
                config.getOrSaveInt("clans.map.maxMapDistance", 645),
                config.getOrSaveInt("clans.map.maxProcess", 64));
    }

}
