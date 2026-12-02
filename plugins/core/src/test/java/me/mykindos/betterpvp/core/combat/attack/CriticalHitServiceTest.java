package me.mykindos.betterpvp.core.combat.attack;

import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Critical hits: a fully charged melee hit from a player falling through the air, not sprinting, swimming, climbing,
 * riding or under a potion that changes how they fall, against something living.
 */
class CriticalHitServiceTest {

    private final MeleeCombatSettings settings = mock(MeleeCombatSettings.class);
    private final CriticalHitService service = new CriticalHitService(settings);
    private Player attacker;
    private DamageEvent hit;

    @BeforeEach
    void setUp() {
        when(settings.isCriticalHitsEnabled()).thenReturn(true);
        attacker = mock(Player.class);
        when(attacker.getFallDistance()).thenReturn(0.5f);
        final DamageCause melee = mock(DamageCause.class);
        when(melee.getCategories()).thenReturn(List.of(DamageCauseCategory.MELEE));
        hit = mock(DamageEvent.class);
        when(hit.getDamager()).thenReturn(attacker);
        when(hit.getCause()).thenReturn(melee);
        when(hit.isDamageeLiving()).thenReturn(true);
        when(hit.getAttackStrengthScale()).thenReturn(1.0);
    }

    @Test
    @DisplayName("A charged melee hit while falling is critical")
    void fallingHitIsCritical() {
        assertTrue(service.isCritical(hit));
    }

    @Test
    @DisplayName("Crits switched off, or a hit that isn't a charged player melee hit on something living, is not critical")
    void notAMeleeCrit() {
        assertNotCritical(event -> when(settings.isCriticalHitsEnabled()).thenReturn(false));
        assertNotCritical(event -> when(event.getDamager()).thenReturn(mock(LivingEntity.class)));
        assertNotCritical(event -> when(event.getCause().getCategories()).thenReturn(List.of()));
        assertNotCritical(event -> when(event.isProjectile()).thenReturn(true));
        assertNotCritical(event -> when(event.isDamageeLiving()).thenReturn(false));
        assertNotCritical(event -> when(event.getAttackStrengthScale()).thenReturn(MeleeCombatSettings.STRONG_ATTACK_THRESHOLD));
    }

    @Test
    @DisplayName("Standing, sprinting, swimming, climbing, riding, or blind, slow falling or levitating is not critical")
    void notFalling() {
        assertNotCritical(event -> when(attacker.getFallDistance()).thenReturn(0f));
        assertNotCritical(event -> when(attacker.isOnGround()).thenReturn(true));
        assertNotCritical(event -> when(attacker.isSprinting()).thenReturn(true));
        assertNotCritical(event -> when(attacker.isInWater()).thenReturn(true));
        assertNotCritical(event -> when(attacker.isClimbing()).thenReturn(true));
        assertNotCritical(event -> when(attacker.isInsideVehicle()).thenReturn(true));
        assertNotCritical(event -> when(attacker.hasPotionEffect(PotionEffectType.BLINDNESS)).thenReturn(true));
        assertNotCritical(event -> when(attacker.hasPotionEffect(PotionEffectType.SLOW_FALLING)).thenReturn(true));
        assertNotCritical(event -> when(attacker.hasPotionEffect(PotionEffectType.LEVITATION)).thenReturn(true));
    }

    @Test
    @DisplayName("A crit shows particles on the target, and plays the crit sound only for a player attacker")
    void effects() {
        final World world = mock(World.class);
        final Entity target = mock(Entity.class);
        when(target.getWorld()).thenReturn(world);
        when(target.getLocation()).thenReturn(new Location(world, 0, 64, 0));
        when(target.getHeight()).thenReturn(2.0);
        when(attacker.getWorld()).thenReturn(world);
        when(attacker.getLocation()).thenReturn(new Location(world, 1, 64, 0));
        when(hit.getDamagee()).thenReturn(target);

        service.playEffects(hit);
        verify(world).spawnParticle(eq(Particle.CRIT), eq(new Location(world, 0, 65, 0)), eq(10), anyDouble(),
                anyDouble(), anyDouble(), anyDouble());
        verify(world).playSound(any(Location.class), eq(Sound.ENTITY_PLAYER_ATTACK_CRIT), eq(1.0f), eq(1.0f));

        final World other = mock(World.class);
        when(target.getWorld()).thenReturn(other);
        when(hit.getDamager()).thenReturn(mock(LivingEntity.class));
        service.playEffects(hit);
        verify(other).spawnParticle(eq(Particle.CRIT), any(Location.class), anyInt(), anyDouble(), anyDouble(),
                anyDouble(), anyDouble());
        verify(other, never()).playSound(any(Location.class), any(Sound.class), any(Float.class), any(Float.class));
    }

    /** Starts from a critical hit, makes one change to it, and checks the hit is no longer critical. */
    private void assertNotCritical(Consumer<DamageEvent> change) {
        setUp();
        change.accept(hit);
        assertFalse(service.isCritical(hit));
    }
}
