package me.mykindos.betterpvp.clans.world.sailing;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Voyage settings from the {@code clans.voyage} section of {@code config.yml}.
 */
@Value
public class VoyageConfig {

    String oceanTemplate;
    int expeditions;

    public static VoyageConfig read(ExtendedYamlConfiguration config) {
        return new VoyageConfig(
                config.getOrSaveString("clans.voyage.ocean-template", "templates/islands/ocean"),
                config.getOrSaveInt("clans.voyage.expeditions", 3));
    }

}
