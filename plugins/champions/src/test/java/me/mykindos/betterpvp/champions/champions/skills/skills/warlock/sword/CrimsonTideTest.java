package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.data.BloodSphereProjectile;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import org.bukkit.Location;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Crimson Tide: while the launch click stays held the orb follows the crosshair; once it is let go, the next click
 * brings the orb back at once.
 */
@DisplayName("Crimson Tide")
class CrimsonTideTest {

    private final BloodSphereInteraction sphere = mock(BloodSphereInteraction.class);
    private final BloodSphereProjectile orb = mock(BloodSphereProjectile.class);
    private final ActorStateStore state = InteractionRuns.state();
    private PlayerMock warlock;
    private CrimsonTideInteraction tide;
    private boolean holding;
    private long now = 1_000_000L;

    /** Blood Sphere's default Crimson Tide steered speed (half its passive 16) and turn rate. */
    private static final double STEER_SPEED = 8.0;
    private static final double TURN_RATE = 12.0;

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        warlock = server.addPlayer();
        // Facing +z from the origin
        warlock.teleport(new Location(warlock.getWorld(), 0, 64, 0, 0, 0));

        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final BloodSphere skill = new BloodSphere(champions, mock(ChampionsManager.class));
        skill.loadConfig();
        when(sphere.getSkill()).thenReturn(skill);
        when(orb.getLocation()).thenReturn(new Location(warlock.getWorld(), 3, 65.62, 4));

        tide = new CrimsonTideInteraction(sphere, InteractionRuns.levels(1), mock(SkillCosts.class), state,
                player -> holding, () -> now);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("while the click is held the orb turns toward the crosshair")
    void steersWhileHeld() {
        launched();
        holding = true;

        tide.steer(warlock);

        final ArgumentCaptor<Vector> direction = ArgumentCaptor.forClass(Vector.class);
        verify(orb).steer(direction.capture(), eq(STEER_SPEED), eq(Math.toRadians(TURN_RATE)));
        assertTrue(direction.getValue().getX() < 0, "pulled back toward the line the warlock looks along");
        assertTrue(direction.getValue().getZ() > 0, "and kept moving forward");
        assertTrue(tide.steering(warlock));
    }

    @Test
    @DisplayName("letting go ends the steering for good")
    void releaseEndsSteering() {
        launched();
        holding = false;
        now += CrimsonTideInteraction.HOLD_GAP_MS + 1;
        tide.steer(warlock);

        holding = true;
        tide.steer(warlock);

        verify(orb, never()).steer(any(), anyDouble(), anyDouble());
        assertFalse(tide.steering(warlock));
    }

    @Test
    @DisplayName("the held click is ignored; after letting go, a click recalls the orb at once and costs nothing")
    void recall() {
        launched();
        holding = true;
        assertInstanceOf(InteractionResult.Fail.class, tide.beforeCosts(warlock, 1, new InteractionContext()));
        verify(orb, never()).returnNow();

        holding = false;
        now += CrimsonTideInteraction.HOLD_GAP_MS + 1;
        tide.steer(warlock);
        now += 50;
        assertInstanceOf(InteractionResult.Fail.class, tide.beforeCosts(warlock, 1, new InteractionContext()));
        verify(orb).returnNow();
    }

    @Test
    @DisplayName("a held click that repeats keeps steering and never recalls, even when the hold detector misses it")
    void repeatingClickIsAHold() {
        launched();
        holding = false;
        for (int i = 0; i < 10; i++) {
            now += 200; // a held right click repeats every 4 ticks
            assertInstanceOf(InteractionResult.Fail.class, tide.beforeCosts(warlock, 1, new InteractionContext()));
            tide.steer(warlock);
            assertTrue(tide.steering(warlock));
        }
        verify(orb, never()).returnNow();
        verify(orb, org.mockito.Mockito.times(10)).steer(any(), anyDouble(), anyDouble());

        now += CrimsonTideInteraction.HOLD_GAP_MS + 1;
        tide.steer(warlock);
        assertFalse(tide.steering(warlock));
        assertInstanceOf(InteractionResult.Fail.class, tide.beforeCosts(warlock, 1, new InteractionContext()));
        verify(orb).returnNow();
    }

    @Test
    @DisplayName("a steered orb slows to its steered speed and swings round smoothly instead of snapping")
    void steeredOrbIsSlowAndTurnsSmoothly() {
        final BloodSphereProjectile real = projectile();
        real.redirect(new Vector(0, 0, 16)); // Blood Sphere's passive travel speed, heading +z

        // The crosshair is straight to the side: one tick turns it by the turn rate, no more
        real.steer(new Vector(1, 0, 0), STEER_SPEED, Math.toRadians(TURN_RATE));
        assertEquals(STEER_SPEED, real.getVelocity().length(), 1.0E-9);
        assertEquals(TURN_RATE, Math.toDegrees(real.getVelocity().angle(new Vector(0, 0, 1))), 1.0E-6);

        // A small correction is taken whole
        real.redirect(new Vector(0, 0, STEER_SPEED));
        real.steer(new Vector(0.1, 0, 1), STEER_SPEED, Math.toRadians(TURN_RATE));
        assertEquals(0, real.getVelocity().angle(new Vector(0.1, 0, 1)), 1.0E-6);
        assertEquals(STEER_SPEED, real.getVelocity().length(), 1.0E-9);
    }

    @Test
    @DisplayName("a steered orb never speeds up past what it already travels at")
    void steeringNeverSpeedsUp() {
        final BloodSphereProjectile real = projectile();
        real.redirect(new Vector(0, 0, 6)); // draining: Blood Sphere's apply travel speed

        real.steer(new Vector(0, 0, 1), STEER_SPEED, Math.toRadians(TURN_RATE));
        assertEquals(6, real.getVelocity().length(), 1.0E-9);
    }

    @Test
    @DisplayName("with no orb out a click launches one")
    void launchesWithNoOrb() {
        when(sphere.spheres(warlock)).thenReturn(List.of());

        assertNull(tide.beforeCosts(warlock, 1, new InteractionContext()));
    }

    private BloodSphereProjectile projectile() {
        return new BloodSphereProjectile(warlock, 0.5, new Location(warlock.getWorld(), 0, 65, 0), 10_000L, 1f,
                10, 2, 3, 0.5, 16, 6, 3, 1, sphere.getSkill(), mock(DamageEventProcessor.class),
                mock(Champions.class));
    }

    private void launched() {
        when(sphere.spheres(warlock)).thenReturn(List.of(orb));
        tide.fired(warlock, 1, new InteractionContext(), List.of(orb));
    }
}
