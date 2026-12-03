package me.mykindos.betterpvp.clans.clans.insurance;

import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Insurance settings read the keys the old {@code @Config} fields read, with the same defaults.
 */
class InsuranceConfigTest {

    @Test
    void anEmptyConfigGetsTheOldDefaults() {
        final ExtendedYamlConfiguration yaml = new ExtendedYamlConfiguration();
        final InsuranceConfig config = InsuranceConfig.read(yaml);

        assertTrue(config.isEnabled());
        assertEquals(24, config.getDurationHours());
        assertEquals(List.of("TNT", "ENCHANTING_TABLE", "RED_BED"), config.getNonRestorableBlocks());
        assertEquals(List.of("TNT", "ENCHANTING_TABLE", "RED_BED"), yaml.getStringList("clans.insurance.nonRestorableBlocks"));
    }

    @Test
    void aBlockListInTheFileIsReadAsIs() {
        final ExtendedYamlConfiguration yaml = new ExtendedYamlConfiguration();
        yaml.set("clans.insurance.nonRestorableBlocks", List.of("TNT", "IRON_BLOCK"));
        yaml.set("clans.insurance.durationInHours", 12);
        yaml.set("clans.insurance.enabled", false);
        final InsuranceConfig config = InsuranceConfig.read(yaml);

        assertEquals(List.of("TNT", "IRON_BLOCK"), config.getNonRestorableBlocks());
        assertEquals(12, config.getDurationHours());
        assertEquals(false, config.isEnabled());
    }

}
