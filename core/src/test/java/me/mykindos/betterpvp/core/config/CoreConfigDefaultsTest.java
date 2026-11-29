package me.mykindos.betterpvp.core.config;

import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.combat.CombatConfig;
import me.mykindos.betterpvp.core.command.CommandsConfig;
import me.mykindos.betterpvp.core.cutscene.CutsceneConfig;
import me.mykindos.betterpvp.core.discord.DiscordConfig;
import me.mykindos.betterpvp.core.effects.ProtectionConfig;
import me.mykindos.betterpvp.core.energy.EnergyConfig;
import me.mykindos.betterpvp.core.framework.agones.AgonesConfig;
import me.mykindos.betterpvp.core.framework.economy.CoinDropConfig;
import me.mykindos.betterpvp.core.framework.metrics.MetricsConfig;
import me.mykindos.betterpvp.core.framework.updater.UpdaterConfig;
import me.mykindos.betterpvp.core.item.impl.interaction.TreeFellerConfig;
import me.mykindos.betterpvp.core.item.overload.OverloadConfig;
import me.mykindos.betterpvp.core.repair.RepairConfig;
import me.mykindos.betterpvp.core.repair.SalvageConfig;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackConfig;
import me.mykindos.betterpvp.core.tips.TipConfig;
import me.mykindos.betterpvp.core.tracking.ActivityConfig;
import me.mykindos.betterpvp.core.trade.TradeConfig;
import me.mykindos.betterpvp.core.world.WorldConfig;
import org.junit.jupiter.api.Test;

import java.util.List;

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

    @Test
    void combat() {
        final CombatConfig config = CombatConfig.read(file);
        assertTrue(config.isAttackCooldownEnabled());
        assertFalse(config.isShowKillerHealth());
        assertEquals(0.1, config.getHitboxExpansion());
        assertEquals(List.of("TNT"), config.getValuableItems());
        assertEquals(1.1, config.getDamageIndicatorScale());
        assertTrue(config.isHealthBarsEnabled());
    }

    @Test
    void coinsMetricsAndUpdates() {
        assertTrue(CoinDropConfig.read(file).isDropCoinsOnDeath());
        assertEquals(0.10, CoinDropConfig.read(file).getPercentCoinsDroppedOnDeath());
        assertFalse(MetricsConfig.read(file).isEnabled());
        assertEquals(9464, MetricsConfig.read(file).getPort());
        assertFalse(UpdaterConfig.read(file).isAllowRollover());
    }

    @Test
    void clientAgonesCommandsAndWorld() {
        final ClientConfig client = ClientConfig.read(file);
        assertTrue(client.isStatsEnabled());
        assertEquals(100, client.getMaxPlayers());
        assertEquals(5000, client.getDefaultCoins());
        assertEquals("shop.betterpvp.net", client.getShop());
        final AgonesConfig agones = AgonesConfig.read(file);
        assertEquals(6, agones.getCampSlots());
        assertEquals(120, agones.getDrainCountdownSeconds());
        assertEquals(5000, CommandsConfig.read(file).getDailyCoins());
        assertTrue(CommandsConfig.read(file).isOnlyStaffSeeOthersPing());
        assertFalse(WorldConfig.read(file).isHungerEnabled());
        assertEquals(20, WorldConfig.read(file).getExcursionGatherSeconds());
    }

    @Test
    void cutsceneProtectionItemsAndTrade() {
        assertEquals(65, CutsceneConfig.read(file).getLetterboxTopHeight());
        assertEquals(6, CutsceneConfig.read(file).getLetterboxSlideTicks());
        assertEquals(10.0, ProtectionConfig.read(file).getReserveTime());
        assertEquals(35, TreeFellerConfig.read(file).getMaxBlocks());
        final OverloadConfig overload = OverloadConfig.read(file);
        assertTrue(overload.isEnabled());
        assertEquals(3, overload.getCap());
        assertEquals("LEGENDARY", overload.getRarityThreshold());
        assertEquals(120, TradeConfig.read(file).getNegotiationSeconds());
    }

}
