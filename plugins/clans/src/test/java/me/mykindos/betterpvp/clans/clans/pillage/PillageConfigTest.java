package me.mykindos.betterpvp.clans.clans.pillage;

import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pillage settings read the keys the old {@code @Config} fields read, with the same defaults.
 */
class PillageConfigTest {

    @Test
    void anEmptyConfigGetsTheOldDefaults() {
        final PillageConfig config = PillageConfig.read(new ExtendedYamlConfiguration());

        assertTrue(config.isProtection());
        assertEquals(4, config.getNoDominanceCooldownHours());
        assertEquals(0, config.getTimeRemovedOnKill());
    }

}
