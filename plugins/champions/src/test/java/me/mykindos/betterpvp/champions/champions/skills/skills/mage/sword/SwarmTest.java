package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageTests;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import org.bukkit.Location;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Swarm: while right click is held, the mage sends out a bat every tick. A bat that reaches an enemy deals 1 damage
 * and is spent, and a player it hits is shocked, at most once every half second. Bats last 2 seconds.
 */
@DisplayName("Swarm")
class SwarmTest {

    private final ChampionsManager manager = mock(ChampionsManager.class, RETURNS_DEEP_STUBS);
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final EnergyService energy = mock(EnergyService.class);
    private final EffectManager effects = mock(EffectManager.class);
    private final DamageEventProcessor damage = mock(DamageEventProcessor.class);
    private final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
    private final Gamer gamer = mock(Gamer.class);
    private final SkillLevelService levels = InteractionRuns.levels(1);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock mage;
    private PlayerMock enemy;
    private Location here;
    private Swarm swarm;
    private SkillProjectiles projectiles;
    private SwarmInteraction interaction;

    @BeforeEach
    void setUp() {
        // The stat lookup is a real one with no modifiers, not a deep stub that would turn every stat into 0
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        server = MockBukkit.mock();
        // The shock effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        mage = server.addPlayer();
        here = new Location(mage.getWorld(), 0.5, 64, 0.5);
        // Nearby searches only look in loaded chunks
        mage.getWorld().loadChunk(0, 0);
        mage.teleport(here);
        enemy = server.addPlayer();
        enemy.teleport(here.clone().add(0.3, 0, 0));
        // Without clans every nearby entity is whatever was asked for, so everyone here is an enemy
        server.getPluginManager().registerEvent(FetchNearbyEntityEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (listener, event) -> ((FetchNearbyEntityEvent<?>) event).getEntities()
                        .forEach(entry -> entry.setValue(EntityProperty.ENEMY)),
                MockBukkit.createMockPlugin());
        when(clients.search().online(any(Player.class)).getGamer()).thenReturn(gamer);
        when(gamer.isHoldingRightClick()).thenReturn(true);
        when(energy.use(any(), anyString(), anyDouble(), anyBoolean())).thenReturn(true);
        build();
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("while right click is held it sends out a bat every tick, marked as the mage's, for energy each one")
    void sendsBats() {
        final InteractionContext context = new InteractionContext();
        interaction.start(mage, 1, context);

        interaction.tick(mage, 1, context);
        interaction.tick(mage, 1, context);

        assertEquals(2, bats().size());
        assertTrue(bats().stream().allMatch(UtilEntity::isPlayerSpawned));
        assertEquals(2, projectiles.of(mage, swarm).size());
        verify(energy, times(2)).use(mage, "Swarm", swarm.getEnergy(mage, 1) / 20, true);
    }

    @Test
    @DisplayName("letting go of right click, or running out of energy, stops the bats")
    void stops() {
        final InteractionContext context = new InteractionContext();
        interaction.start(mage, 1, context);
        when(gamer.isHoldingRightClick()).thenReturn(false);
        assertEquals(InteractionResult.Success.ADVANCE, interaction.tick(mage, 1, context));

        when(gamer.isHoldingRightClick()).thenReturn(true);
        when(energy.use(any(), anyString(), anyDouble(), anyBoolean())).thenReturn(false);
        assertEquals(InteractionResult.Success.ADVANCE, interaction.tick(mage, 1, context));

        assertTrue(bats().isEmpty());
    }

    @Test
    @DisplayName("a bat on an enemy deals 1 damage, shocks them for 0.8 seconds and is spent")
    void batHits() {
        final SwarmInteraction.BatFlight bat = interaction.sendBat(mage, 1);

        interaction.flutter(bat);

        final ArgumentCaptor<DamageEvent> hit = ArgumentCaptor.forClass(DamageEvent.class);
        verify(damage).processDamageEvent(hit.capture());
        assertEquals(enemy, hit.getValue().getDamagee());
        assertEquals(mage, hit.getValue().getDamager());
        assertEquals(1.0, hit.getValue().getModifiedDamage(), 1e-9);
        verify(effects).addEffect(enemy, EffectTypes.SHOCK, 800L);
        assertTrue(bats().isEmpty());
        assertTrue(bat.isFinished(), "a spent bat is done");
    }

    @Test
    @DisplayName("a player is hit by one bat at most every half second, whoever's bats they are")
    void hitCooldown() {
        final SwarmInteraction.BatFlight first = interaction.sendBat(mage, 1);
        final SwarmInteraction.BatFlight second = interaction.sendBat(mage, 1);

        interaction.flutter(first);
        interaction.flutter(second);

        verify(damage, times(1)).processDamageEvent(any());
        assertEquals(1, bats().size());
    }

    @Test
    @DisplayName("an enemy a couple of blocks from the bat isn't hit")
    void outOfReach() {
        enemy.teleport(here.clone().add(2, 0, 0));
        final SwarmInteraction.BatFlight bat = interaction.sendBat(mage, 1);

        interaction.flutter(bat);

        verify(damage, never()).processDamageEvent(any());
        assertFalse(bat.isFinished());
    }

    @Test
    @DisplayName("bats are done once their lifespan runs out, and go when they are")
    void batsExpire() throws InterruptedException {
        config.set("skills.mage.swarm.batLifespan", 0.0);
        build();
        final SwarmInteraction.BatFlight bat = interaction.sendBat(mage, 1);

        Thread.sleep(2);
        projectiles.tick();

        assertTrue(bat.isFinished());
        assertTrue(bats().isEmpty());
        assertTrue(projectiles.of(mage, swarm).isEmpty());
    }

    @Test
    @DisplayName("a spent bat hits nothing more, even a mob that has no hit cooldown (CLANS-271)")
    void aSpentBatIsDone() {
        enemy.teleport(here.clone().add(20, 0, 0));
        here.getWorld().spawn(here.clone().add(0.3, 0, 0), Zombie.class);
        final SwarmInteraction.BatFlight bat = interaction.sendBat(mage, 1);

        interaction.flutter(bat);
        interaction.flutter(bat);
        interaction.flutter(bat);

        verify(damage, times(1)).processDamageEvent(any());
    }

    @Test
    @DisplayName("a bat lasts the whole configured lifespan, fractions of a second included (CLANS-271)")
    void lifespanKeepsFractions() throws InterruptedException {
        config.set("skills.mage.swarm.batLifespan", 0.5);
        build();
        // Out of reach, so no hit spends the bat
        enemy.teleport(here.clone().add(20, 0, 0));
        final SwarmInteraction.BatFlight bat = interaction.sendBat(mage, 1);

        Thread.sleep(2);
        projectiles.tick();

        assertFalse(bat.isFinished());
        assertEquals(1, bats().size());
    }

    @Test
    @DisplayName("a bat reaches 0.8 blocks out, and 1.2 blocks when it is between the target's feet and eyes (CLANS-272)")
    void reach() {
        final Location feet = enemy.getLocation();
        assertTrue(Swarm.hitPlayer(feet.clone().add(0.7, 3, 0), enemy));
        assertTrue(Swarm.hitPlayer(feet.clone().add(1.0, 1, 0), enemy));
        assertFalse(Swarm.hitPlayer(feet.clone().add(1.0, 3, 0), enemy));
        assertFalse(Swarm.hitPlayer(feet.clone().add(1.0, -0.5, 0), enemy));
        assertFalse(Swarm.hitPlayer(feet.clone().add(1.5, 1, 0), enemy));
    }

    private Collection<Bat> bats() {
        return mage.getWorld().getEntitiesByClass(Bat.class).stream().filter(Bat::isValid).toList();
    }

    private void build() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        swarm = new Swarm(champions, manager) {
            @Override
            public boolean isHolding(Player player) {
                return true;
            }
        };
        swarm.loadConfig();
        projectiles = MageTests.projectiles(levels);
        interaction = new SwarmInteraction(swarm, levels, mock(SkillCosts.class), mock(ChannelInterrupts.class),
                clients, energy, effects, damage, projectiles, InteractionRuns.state());
    }
}
