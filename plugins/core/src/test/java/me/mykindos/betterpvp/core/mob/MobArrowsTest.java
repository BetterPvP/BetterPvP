package me.mykindos.betterpvp.core.mob;

import dev.brauw.golem.api.mob.Mob;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("An arrow that a mob shoots")
class MobArrowsTest {

    private final World world = mock(World.class);
    private final Mob mob = mock(Mob.class);
    private final org.bukkit.entity.Mob shooter = mock(org.bukkit.entity.Mob.class);
    private final LivingEntity target = mock(LivingEntity.class);
    private final Arrow arrow = mock(Arrow.class);

    @BeforeEach
    void setUp() {
        when(mob.getEntity()).thenReturn(shooter);
        when(shooter.getEyeLocation()).thenReturn(new Location(world, 0, 65, 0));
        when(target.getHeight()).thenReturn(2.0);
        when(world.spawnArrow(any(), any(), anyFloat(), anyFloat())).thenReturn(arrow);
    }

    @Test
    @DisplayName("does its damage at its speed, belongs to the mob and can't be picked up")
    void arrow() {
        aimAt(10);

        verify(arrow).setDamage(3);
        verify(arrow).setShooter(shooter);
        verify(arrow).setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
    }

    @Test
    @DisplayName("is aimed at the middle of its target, and higher when that is further away")
    void aim() {
        final Vector near = aimAt(4);
        final Vector far = aimAt(20);

        assertEquals(0, near.getX());
        assertEquals(4, near.getZ());
        assertTrue(near.getY() > 0);
        assertTrue(far.getY() / far.getZ() > near.getY() / near.getZ());
    }

    private Vector aimAt(double distance) {
        when(target.getLocation()).thenReturn(new Location(world, 0, 64, distance));
        clearInvocations(world);
        MobArrows.shoot(mob, target, 1.5, 4.5);
        final ArgumentCaptor<Vector> way = ArgumentCaptor.forClass(Vector.class);
        verify(world).spawnArrow(any(), way.capture(), eq(1.5f), eq(0f));
        return way.getValue();
    }
}
