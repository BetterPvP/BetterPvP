package me.mykindos.betterpvp.clans.clans.insurance;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

import java.util.List;

/**
 * Clan insurance from {@code config.yml}: whether broken blocks in a clan's land are restored, for how long, and which
 * blocks never are.
 */
@Value
public class InsuranceConfig {

    boolean enabled;
    int durationHours;
    List<String> nonRestorableBlocks;

    public static InsuranceConfig read(ExtendedYamlConfiguration config) {
        return new InsuranceConfig(
                config.getOrSaveBoolean("clans.insurance.enabled", true),
                config.getOrSaveInt("clans.insurance.durationInHours", 24),
                config.getOrSaveObject("clans.insurance.nonRestorableBlocks",
                        List.of("TNT", "ENCHANTING_TABLE", "RED_BED"), List.class).stream().map(String::valueOf).toList());
    }

}
