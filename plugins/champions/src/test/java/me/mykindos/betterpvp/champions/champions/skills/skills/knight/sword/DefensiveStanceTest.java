package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.energy.EnergyService;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Defensive Stance: while the knight holds right click, a melee hit from in front is blocked and the attacker is hit
 * back for 2. A hit from behind gets through. Holding the stance costs energy every tick, and running dry drops it.
 */
@DisplayName("Defensive Stance")
class DefensiveStanceTest {

    private static final double HIT = 6.0;

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final EnergyService energy = mock(EnergyService.class);
    private final DamageEventProcessor processor = mock(DamageEventProcessor.class);
    private final Gamer gamer = mock(Gamer.class);
    private ServerMock server;
    private PlayerMock knight;
    private DefensiveStance stance;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        knight = server.addPlayer();
        // Facing south, along +z
        knight.teleport(new Location(knight.getWorld(), 0.5, 64, 0.5, 0, 0));
        when(manager.getClientManager()).thenReturn(clients);
        when(manager.getEnergy()).thenReturn(energy);
        when(clients.search().online(knight).getGamer()).thenReturn(gamer);
        when(gamer.isHoldingRightClick()).thenReturn(true);
        stance = stance(new ExtendedYamlConfiguration());
    }

    private DefensiveStance stance(ExtendedYamlConfiguration config) {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        final DefensiveStance skill = new DefensiveStance(champions, manager, processor) {
            @Override
            protected int getLevel(Player player) {
                return 1;
            }
        };
        skill.loadConfig();
        skill.activate(knight, 1);
        return skill;
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a hit from in front is blocked and the attacker takes 2 back")
    void frontHitsAreBlocked() {
        final PlayerMock attacker = attackerAt(0.5, 3.5);

        final DamageEvent hit = melee(attacker);
        stance.onDamage(hit);

        assertEquals(0.0, hit.getModifiedDamage(), 1e-9);
        final ArgumentCaptor<DamageEvent> counter = ArgumentCaptor.forClass(DamageEvent.class);
        verify(processor).processDamageEvent(counter.capture());
        assertSame(attacker, counter.getValue().getDamagee());
        assertSame(knight, counter.getValue().getDamager());
        assertEquals(2.0, counter.getValue().getDamage());
    }

    @Test
    @DisplayName("a hit from behind gets through untouched")
    void rearHitsGetThrough() {
        final DamageEvent hit = melee(attackerAt(0.5, -2.5));
        stance.onDamage(hit);

        assertEquals(HIT, hit.getModifiedDamage(), 1e-9);
        verify(processor, never()).processDamageEvent(any());
    }

    @Test
    @DisplayName("the default 180° arc blocks a hit from 75° to the side, and not one from 100° (CLANS-237)")
    void theArcIsTheConfiguredAngle() {
        final DamageEvent side = melee(attackerAround(75));
        stance.onDamage(side);
        assertEquals(0.0, side.getModifiedDamage(), 1e-9);

        final DamageEvent behindTheSide = melee(attackerAround(100));
        stance.onDamage(behindTheSide);
        assertEquals(HIT, behindTheSide.getModifiedDamage(), 1e-9);
    }

    @Test
    @DisplayName("set to block melee and arrows, it blocks both and nothing else (CLANS-237)")
    void meleeAndArrows() {
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("skills.knight.defensivestance.blocksArrow", true);
        stance = stance(config);

        final DamageEvent hit = melee(attackerAt(0.5, 3.5));
        stance.onDamage(hit);
        assertEquals(0.0, hit.getModifiedDamage(), 1e-9);

        final DamageEvent arrow = new DamageEvent(knight, attackerAt(0.5, 3.5), null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), HIT, "Arrow");
        stance.onDamage(arrow);
        assertEquals(0.0, arrow.getModifiedDamage(), 1e-9);

        final DamageEvent fall = new DamageEvent(knight, attackerAt(0.5, 3.5), null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.FALL), HIT, "Fall");
        stance.onDamage(fall);
        assertEquals(HIT, fall.getModifiedDamage(), 1e-9);
    }

    @Test
    @DisplayName("nothing is blocked once right click is let go, or before the stance is taken")
    void onlyWhileHeld() {
        when(gamer.isHoldingRightClick()).thenReturn(false);
        final DamageEvent released = melee(attackerAt(0.5, 3.5));
        stance.onDamage(released);
        assertEquals(HIT, released.getModifiedDamage(), 1e-9);

        final PlayerMock other = server.addPlayer();
        final DamageEvent notActive = new DamageEvent(other, attackerAt(0.5, 3.5), null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), HIT, "Melee");
        stance.onDamage(notActive);
        assertEquals(HIT, notActive.getModifiedDamage(), 1e-9);

        verify(processor, never()).processDamageEvent(any());
    }

    @Test
    @DisplayName("an arrow isn't blocked with the default settings")
    void arrowsGetThrough() {
        final DamageEvent arrow = new DamageEvent(knight, attackerAt(0.5, 3.5), null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), HIT, "Arrow");
        stance.onDamage(arrow);

        assertEquals(HIT, arrow.getModifiedDamage(), 1e-9);
    }

    @Test
    @DisplayName("running out of energy drops the stance")
    void energyRunsOut() {
        when(energy.use(any(Player.class), anyString(), anyDouble(), anyBoolean())).thenReturn(false);

        stance.useEnergy();
        final DamageEvent hit = melee(attackerAt(0.5, 3.5));
        stance.onDamage(hit);

        assertEquals(HIT, hit.getModifiedDamage(), 1e-9);
    }

    private PlayerMock attackerAt(double x, double z) {
        final PlayerMock attacker = server.addPlayer();
        attacker.teleport(new Location(knight.getWorld(), x, 64, z));
        return attacker;
    }

    /** An attacker 3 blocks away, the given number of degrees off the knight's facing. */
    private PlayerMock attackerAround(double degrees) {
        final double radians = Math.toRadians(degrees);
        return attackerAt(0.5 + 3 * Math.sin(radians), 0.5 + 3 * Math.cos(radians));
    }

    private DamageEvent melee(Player attacker) {
        return new DamageEvent(knight, attacker, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), HIT, "Melee");
    }
}
