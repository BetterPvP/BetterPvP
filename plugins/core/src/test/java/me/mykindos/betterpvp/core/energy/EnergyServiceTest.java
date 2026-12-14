package me.mykindos.betterpvp.core.energy;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.events.DegenerateEnergyEvent;
import me.mykindos.betterpvp.core.energy.events.EnergyEvent;
import me.mykindos.betterpvp.core.energy.events.RegenerateEnergyEvent;
import org.bukkit.GameMode;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * How energy is spent, refilled and capped: what an ability may cost, how fast energy comes back and what stops it,
 * and how an energy reduction effect lowers a cost.
 */
class EnergyServiceTest {

    private static final double MAX = 150;
    private static final double PER_SECOND = 20;

    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private EnergyConfig config = new EnergyConfig(false, 0.5, MAX, PER_SECOND, 8);
    private ServerMock server;
    private PlayerMock player;
    private EnergyService energy;
    private EnergyHandler handler;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        final TypedConfig<EnergyConfig> typed = mock(TypedConfig.class);
        when(typed.get()).thenAnswer(call -> config);
        when(effects.getEffect(any(), eq(EffectTypes.ENERGY_REDUCTION))).thenReturn(Optional.empty());
        energy = new EnergyService(mock(Core.class), cooldowns, typed);
        handler = new EnergyHandler(energy, effects);
        server.getPluginManager().registerEvents(handler, MockBukkit.createMockPlugin());
        // The first read asks listeners for the max through an async event, so it happens off the main thread
        CompletableFuture.runAsync(() -> energy.getEnergy(player.getUniqueId())).join();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void energyStartsFullAtTheConfiguredMax() {
        final UUID nobodyOnline = UUID.randomUUID();

        assertEquals(MAX, energy.getEnergy(nobodyOnline));
        assertEquals(MAX, energy.getMax(nobodyOnline));
    }

    @Test
    void aPlayersEnergyCanFirstBeReadOnTheMainThread() {
        final PlayerMock newcomer = server.addPlayer();

        assertEquals(MAX, energy.getEnergy(newcomer.getUniqueId()));
    }

    @Test
    void changingEnergyBeforeItWasReadStartsFromFull() {
        final PlayerMock newcomer = server.addPlayer();

        energy.reduceEnergy(newcomer.getUniqueId(), 10);
        energy.addEnergyCooldown(newcomer);

        assertEquals(MAX - 10, energy.getEnergy(newcomer.getUniqueId()));
        assertTrue(energy.isOnRegenCooldown(newcomer));
    }

    @Test
    void energyStaysBetweenZeroAndTheMax() {
        final Energy pool = new Energy(50, 100, 0);

        pool.addEnergy(80);
        assertEquals(100, pool.getCurrent());
        pool.reduceEnergy(500);
        assertEquals(0, pool.getCurrent());
        pool.setCurrent(90);
        pool.setMax(60);
        assertEquals(60, pool.getCurrent(), "lowering the max takes the energy over it away");
    }

    @Test
    void anAbilityTheEnergyCoversIsPaidFor() {
        energy.setEnergy(player.getUniqueId(), 100);

        assertTrue(energy.use(player, "Leap", 40, true));

        assertEquals(60, energy.getEnergy(player.getUniqueId()));
    }

    @Test
    void anAbilityTheEnergyDoesNotCoverCostsNothing() {
        energy.setEnergy(player.getUniqueId(), 30);

        assertFalse(energy.use(player, "Leap", 40, false));

        assertEquals(30, energy.getEnergy(player.getUniqueId()));
    }

    @Test
    void aCreativeOperatorUsesAbilitiesForFree() {
        player.setOp(true);
        player.setGameMode(GameMode.CREATIVE);
        energy.setEnergy(player.getUniqueId(), 0);

        assertTrue(energy.use(player, "Leap", 40, true));
        assertEquals(0, energy.getEnergy(player.getUniqueId()));
    }

    @Test
    void anEnergyReductionEffectLowersTheCost() {
        final Effect reduction = mock(Effect.class);
        when(reduction.getAmplifier()).thenReturn(25);
        when(effects.getEffect(player, EffectTypes.ENERGY_REDUCTION)).thenReturn(Optional.of(reduction));
        energy.setEnergy(player.getUniqueId(), 100);

        energy.use(player, "Leap", 40, false);

        assertEquals(70, energy.getEnergy(player.getUniqueId()), 1e-9);
    }

    @Test
    void energyComesBackEachTickOnceTheRegenDelayIsOver() throws InterruptedException {
        energy.setEnergy(player.getUniqueId(), 100);

        energy.tick();
        assertEquals(100 + PER_SECOND / 20, energy.getEnergy(player.getUniqueId()), 1e-9);

        energy.use(player, "Leap", 10, false);
        energy.tick();
        assertEquals(100 + PER_SECOND / 20 - 10, energy.getEnergy(player.getUniqueId()), 1e-9,
                "no energy comes back straight after spending some");

        config = new EnergyConfig(false, 0.05, MAX, PER_SECOND, 8);
        Thread.sleep(80);
        energy.tick();
        assertEquals(100 + 2 * PER_SECOND / 20 - 10, energy.getEnergy(player.getUniqueId()), 1e-9);
    }

    @Test
    void sprintingRefillsSlowerWhenTheNerfIsOn() {
        config = new EnergyConfig(true, 0.5, MAX, PER_SECOND, 8);
        energy.setEnergy(player.getUniqueId(), 100);
        player.setSprinting(true);

        energy.tick();

        assertEquals(100 + 8.0 / 20, energy.getEnergy(player.getUniqueId()), 1e-9);
    }

    @Test
    void theDeadAndTheFullGetNothingAndPlayersWhoLeftAreForgotten() {
        energy.setEnergy(player.getUniqueId(), 100);
        player.setHealth(0);
        final UUID gone = UUID.randomUUID();
        energy.setEnergy(gone, 10);

        energy.tick();

        assertEquals(100, energy.getEnergy(player.getUniqueId()));
        assertFalse(energy.getEnergyMap().containsKey(gone));
    }

    @Test
    void respawningRefillsEnergy() {
        energy.setEnergy(player.getUniqueId(), 5);

        player.respawn();

        assertEquals(MAX, energy.getEnergy(player.getUniqueId()));
    }

    @Test
    void experienceIsNeverGained() {
        final PlayerExpChangeEvent gain = new PlayerExpChangeEvent(player, 30);

        handler.handleExp(gain);

        assertEquals(0, gain.getAmount());
    }

    @Test
    void naturalRegenIsHeldBackDuringTheDelayButOtherRegenIsNot() {
        energy.setEnergy(player.getUniqueId(), 100);
        energy.addEnergyCooldown(player);

        final RegenerateEnergyEvent natural = new RegenerateEnergyEvent(player, 5, EnergyEvent.Cause.NATURAL);
        final RegenerateEnergyEvent other = new RegenerateEnergyEvent(player, 5, EnergyEvent.Cause.USE);
        handler.onRegen(natural);
        handler.onRegen(other);

        assertTrue(natural.isCancelled());
        assertFalse(other.isCancelled());
    }

    @Test
    void spendingStartsTheDelayOnlyForAbilities() {
        energy.setEnergy(player.getUniqueId(), 100);

        handler.onDegenerateFinal(new DegenerateEnergyEvent(player, 5, EnergyEvent.Cause.NATURAL));
        assertFalse(energy.isOnRegenCooldown(player));

        handler.onDegenerateFinal(new DegenerateEnergyEvent(player, 5, EnergyEvent.Cause.USE));
        assertTrue(energy.isOnRegenCooldown(player));
    }
}
