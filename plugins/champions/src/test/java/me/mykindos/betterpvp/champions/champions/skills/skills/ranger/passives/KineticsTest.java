package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Kinetics: each arrow the ranger lands stores a charge, up to a cap, and takes away the knockback. Stored charges
 * let the ranger double jump, spending them all for a launch that grows with the charge. Charges fade one at a time.
 */
@DisplayName("Kinetics")
class KineticsTest {

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
    private ServerMock server;
    private PlayerMock ranger;
    private PlayerMock target;
    private Kinetics kinetics;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        ranger = server.addPlayer();
        target = server.addPlayer();
        ranger.teleport(new Location(ranger.getWorld(), 0, 64, 0));
        when(manager.getClientManager()).thenReturn(mock(ClientManager.class, RETURNS_DEEP_STUBS));
        kinetics = kinetics();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("stores 1 charge at level 1 and one more each level, and they fade after 5 seconds")
    void defaultNumbers() {
        assertEquals(1, kinetics.getStoredVelocityCount(1));
        assertEquals(2, kinetics.getStoredVelocityCount(2));
        assertEquals(5.0, kinetics.getDamageResetTime(2));
    }

    @Test
    @DisplayName("a landed arrow stores a charge, lets the ranger jump again and takes away the knockback")
    void arrowsStoreCharges() {
        final DamageEvent hit = arrowHit();
        kinetics.onProjectileHit(hit);
        kinetics.updateKineticsData();

        assertFalse(hit.isKnockback());
        assertTrue(ranger.getAllowFlight());
    }

    @Test
    @DisplayName("the double jump spends the charges and books the fall protection")
    void doubleJumping() {
        kinetics.onProjectileHit(arrowHit());
        kinetics.onProjectileHit(arrowHit());

        kinetics.doubleJump(new PlayerToggleFlightEvent(ranger, true));

        verify(scheduler).addTask(any());
        assertFalse(ranger.getAllowFlight());
        // Nothing is left to spend
        kinetics.doubleJump(new PlayerToggleFlightEvent(ranger, true));
        verify(scheduler).addTask(any());
    }

    @Test
    @DisplayName("without a charge the jump does nothing")
    void noCharge() {
        kinetics.doubleJump(new PlayerToggleFlightEvent(ranger, true));

        verify(scheduler, never()).addTask(any());
    }

    @Test
    @DisplayName("a ranger without the skill stores nothing and keeps the knockback")
    void withoutTheSkill() {
        kinetics = kinetics(0);

        final DamageEvent hit = arrowHit();
        kinetics.onProjectileHit(hit);
        kinetics.doubleJump(new PlayerToggleFlightEvent(ranger, true));

        assertTrue(hit.isKnockback());
        verify(scheduler, never()).addTask(any());
    }

    @Test
    @DisplayName("stored charges fade one at a time, and the last one takes the second jump with it")
    void chargesFade() throws InterruptedException {
        config.set("skills.ranger.kinetics.damageResetTime", 0.0);
        kinetics = kinetics();
        kinetics.onProjectileHit(arrowHit());
        kinetics.onProjectileHit(arrowHit());

        Thread.sleep(2);
        kinetics.updateKineticsData();
        assertTrue(ranger.getAllowFlight(), "one charge is left");

        Thread.sleep(2);
        kinetics.updateKineticsData();
        assertFalse(ranger.getAllowFlight());
        kinetics.doubleJump(new PlayerToggleFlightEvent(ranger, true));
        verify(scheduler, never()).addTask(any());
    }

    private Kinetics kinetics() {
        return kinetics(2);
    }

    private Kinetics kinetics(int level) {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        final Kinetics skill = new Kinetics(champions, manager, scheduler) {
            @Override
            protected int getLevel(Player player) {
                return level;
            }
        };
        skill.loadConfig();
        return skill;
    }

    private DamageEvent arrowHit() {
        final Arrow arrow = mock(Arrow.class);
        final DamageSource source = mock(DamageSource.class);
        when(source.isIndirect()).thenReturn(true);
        when(source.getDirectEntity()).thenReturn(arrow);
        return new DamageEvent(target, ranger, arrow, source,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), 6.0);
    }
}
