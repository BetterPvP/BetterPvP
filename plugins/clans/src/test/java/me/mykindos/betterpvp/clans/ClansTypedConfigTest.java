package me.mykindos.betterpvp.clans;

import me.mykindos.betterpvp.clans.clans.map.MapConfig;
import me.mykindos.betterpvp.clans.clans.pillage.PillageConfig;
import me.mykindos.betterpvp.clans.clans.protection.ClansProtectionConfig;
import me.mykindos.betterpvp.clans.world.generic.DayNightConfig;
import me.mykindos.betterpvp.clans.world.mine.TrainingMineConfig;
import me.mykindos.betterpvp.clans.world.sailing.VoyageConfig;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The typed configs read the same paths, with the same defaults, as the {@code @Config} fields they replaced, and write
 * the defaults into the file.
 */
class ClansTypedConfigTest {

    @Test
    void mapDefaults() {
        final ExtendedYamlConfiguration file = new ExtendedYamlConfiguration();
        final MapConfig config = MapConfig.read(file);

        assertTrue(config.isEnabled());
        assertEquals(1, config.getUpdateInterval());
        assertEquals("CASCADE", config.getBackground());
        assertEquals("#3a6a9a", config.getUnknownColor());
        assertTrue(config.isPlayerCaptions());
        assertTrue(config.isDeathLandmarks());
        assertEquals(645, config.getMaxMapDistance());
        assertEquals(64, config.getMaxProcess());
        assertEquals(645, file.getInt("clans.map.maxMapDistance"));
    }

    @Test
    void mapReadsTheFile() {
        final ExtendedYamlConfiguration file = new ExtendedYamlConfiguration();
        file.set("clans.map.enabled", false);
        file.set("clans.map.maxProcess", 8);

        final MapConfig config = MapConfig.read(file);

        assertFalse(config.isEnabled());
        assertEquals(8, config.getMaxProcess());
    }

    @Test
    void pillageDefaults() {
        final ExtendedYamlConfiguration file = new ExtendedYamlConfiguration();

        assertTrue(PillageConfig.read(file).isProtection());
        assertTrue(file.getBoolean("clans.pillage.protection"));
    }

    @Test
    void protectionDefaults() {
        assertFalse(ClansProtectionConfig.read(new ExtendedYamlConfiguration())
                .isPreventNonSafeNonOwnTerritoryEntrance());
    }

    @Test
    void trainingMineDefaults() {
        final TrainingMineConfig config = TrainingMineConfig.read(new ExtendedYamlConfiguration());

        assertEquals(300, config.getPickaxeCooldownSeconds());
        assertEquals(24, config.getSetCost());
    }

    @Test
    void voyageDefaults() {
        final VoyageConfig config = VoyageConfig.read(new ExtendedYamlConfiguration());

        assertEquals("templates/islands/ocean", config.getOceanTemplate());
        assertEquals(3, config.getExpeditions());
    }

    @Test
    void dayNightDefaults() {
        final DayNightConfig config = DayNightConfig.read(new ExtendedYamlConfiguration());

        assertEquals(BPvPWorld.MAIN_WORLD_NAME, config.getMainWorld());
        assertTrue(config.isFastNight());
    }

}
