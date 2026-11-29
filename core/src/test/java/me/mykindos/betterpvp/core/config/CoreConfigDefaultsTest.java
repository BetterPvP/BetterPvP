package me.mykindos.betterpvp.core.config;

import me.mykindos.betterpvp.core.discord.DiscordConfig;
import me.mykindos.betterpvp.core.energy.EnergyConfig;
import me.mykindos.betterpvp.core.repair.RepairConfig;
import me.mykindos.betterpvp.core.repair.SalvageConfig;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackConfig;
import me.mykindos.betterpvp.core.tips.TipConfig;
import me.mykindos.betterpvp.core.tracking.ActivityConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * An empty config file gives core's typed settings the defaults the old fields had, and gains each of them.
 */
class CoreConfigDefaultsTest {

    private final ExtendedYamlConfiguration file = new ExtendedYamlConfiguration();

    @Test
    void energy() {
        final EnergyConfig config = EnergyConfig.read(file);
        assertFalse(config.isNerfEnergyRegen());
        assertEquals(150.0, config.getMaxEnergy());
        assertEquals(15.0, config.getEnergyPerSecond());
        assertEquals(150.0, file.getDouble("energy.max-energy"));
    }

    @Test
    void repairAndSalvage() {
        assertEquals(3, RepairConfig.read(file).getRequiredSwings());
        assertEquals(0.10, RepairConfig.read(file).getBaseFraction());
        final SalvageConfig salvage = SalvageConfig.read(file);
        assertEquals(1, salvage.getMinYield());
        assertEquals(3, salvage.getMaxYield());
        assertEquals(2, salvage.getPurityBonusHigh());
    }

    @Test
    void activity() {
        final ActivityConfig config = ActivityConfig.read(file);
        assertEquals(0.85, config.getDecayFactor());
        assertEquals(300.0, config.getHotspotThreshold());
        assertEquals(5.0, config.getMinDamageThreshold());
    }

    @Test
    void resourcePackTipsAndDiscord() {
        final ResourcePackConfig pack = ResourcePackConfig.read(file);
        assertTrue(pack.isEnabled());
        assertEquals("staging", pack.getChannel());
        assertEquals(150.0, TipConfig.read(file).getTimeBetweenTips());
        assertEquals("", DiscordConfig.read(file).getChatWebhook());
        assertTrue(file.isSet("core.exceptions.discord-webhook"));
    }

}
