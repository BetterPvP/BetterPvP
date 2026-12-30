package me.mykindos.betterpvp.core.mob;

import dev.brauw.golem.api.mob.Actions;
import dev.brauw.golem.api.mob.Anima;
import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.Places;
import dev.brauw.golem.api.mob.ReadyAction;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.data.SoundProvider;
import me.mykindos.betterpvp.core.combat.events.CustomKnockbackEvent;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.server.ServerLoadEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Hits on and by Golem's mobs")
class MobCombatTest {

    private static final ReadyAction.Hurt HIT = Actions.hurt(Places.here(), 3, 5);

    private final Core core = mock(Core.class);
    private final Mobs mobs = mock(Mobs.class);
    private final Anima anima = mock(Anima.class);
    private final DamageSource source = mock(DamageSource.class);
    private final Mob mob = mock(Mob.class);
    private final org.bukkit.entity.Mob entity = mock(org.bukkit.entity.Mob.class);
    private final LivingEntity boss = mock(LivingEntity.class);
    private final Player player = mock(Player.class);
    private final DamageEvent event = mock(DamageEvent.class);
    private final VanillaDamageCause cause = mock(VanillaDamageCause.class);
    private final MobCombat combat = new MobCombat(core, mobs, () -> Optional.of(anima), mock(DamageEventProcessor.class));

    @BeforeEach
    void setUp() {
        when(mobs.find(any())).thenReturn(Optional.empty());
        when(mobs.find(boss)).thenReturn(Optional.of(mob));
        when(mob.getEntity()).thenReturn(entity);
        when(entity.hasLineOfSight(any(Player.class))).thenReturn(true);
        when(event.getBukkitCause()).thenReturn(DamageCause.ENTITY_ATTACK);
        when(event.getCause()).thenReturn(cause);
        when(cause.getBukkitCause()).thenReturn(DamageCause.ENTITY_ATTACK);
        when(anima.weighDamage(any(), any(), any())).thenReturn(1.0);
    }

    private void hit(LivingEntity damager, LivingEntity damagee) {
        when(event.getDamager()).thenReturn(damager);
        when(event.getDamagee()).thenReturn(damagee);
        when(event.getLivingDamagee()).thenReturn(damagee);
        when(event.getDamageSource()).thenReturn(source);
        when(source.getCausingEntity()).thenReturn(damager);
    }

    @Test
    @DisplayName("a hit follows the states of the mob")
    void states() {
        hit(boss, player);
        when(mob.is(Hits.IGNORE_ARMOUR)).thenReturn(true);
        when(mob.is(Hits.LEAVE_NO_IMMUNITY)).thenReturn(true);
        when(mob.is(Hits.WITHOUT_KNOCKBACK)).thenReturn(true);

        assertTrue(combat.isValid(event));
        assertTrue(combat.processPreCustomDamage(event));

        verify(event).excludeArmorReduction();
        verify(event).setDamageDelay(0);
        verify(event).setKnockback(false);
        verify(player).setNoDamageTicks(0);
    }

    @Test
    @DisplayName("a hit follows the settings of its own, such as from a file")
    void settings() {
        hit(boss, player);
        when(mob.getHit(player)).thenReturn(Optional.of(HIT.piercing().quick().withoutKnockback()));

        assertTrue(combat.ignoresDelay(event));
        assertTrue(combat.processPreCustomDamage(event));

        verify(event).excludeArmorReduction();
        verify(event).setDamageDelay(0);
        verify(event).setKnockback(false);
    }

    @Test
    @DisplayName("a hit without settings, a fire that it lit and a hit by a player change nothing")
    void noSettings() {
        hit(boss, player);
        when(mob.getHit(player)).thenReturn(Optional.of(HIT));
        assertFalse(combat.ignoresDelay(event));
        assertTrue(combat.processPreCustomDamage(event));

        when(mob.getHit(player)).thenReturn(Optional.of(HIT.piercing().quick().withoutKnockback()));
        when(event.getBukkitCause()).thenReturn(DamageCause.FIRE_TICK);
        assertFalse(combat.ignoresDelay(event));
        assertTrue(combat.processPreCustomDamage(event));

        hit(player, boss);
        assertFalse(combat.ignoresDelay(event));

        verify(event, never()).excludeArmorReduction();
        verify(event, never()).setDamageDelay(anyLong());
        verify(event, never()).setKnockback(anyBoolean());
    }

    @Test
    @DisplayName("a hit that spares who blocks only hurts others")
    void blocking() {
        hit(boss, player);
        when(mob.is(Hits.SPARE_BLOCKING)).thenReturn(true);
        assertTrue(combat.processPreCustomDamage(event));

        when(player.isBlocking()).thenReturn(true);
        assertFalse(combat.processPreCustomDamage(event));
    }

    @Test
    @DisplayName("a wall stops a hit, but not an arrow, a fire or what the mob threw")
    void walls() {
        hit(boss, player);
        when(entity.hasLineOfSight(any(Player.class))).thenReturn(false);
        assertFalse(combat.processPreCustomDamage(event));

        when(mob.is(Hits.REACH_UNSEEN)).thenReturn(true);
        assertTrue(combat.processPreCustomDamage(event));

        when(mob.is(Hits.REACH_UNSEEN)).thenReturn(false);
        when(mob.getHit(player)).thenReturn(Optional.of(Actions.hurt(Places.here(), 3, 5)));
        assertFalse(combat.processPreCustomDamage(event));
        when(mob.getHit(player)).thenReturn(Optional.of(Actions.hurt(Places.here(), 3, 5).ofShot()));
        assertTrue(combat.processPreCustomDamage(event));

        when(mob.getHit(player)).thenReturn(Optional.empty());
        when(event.getBukkitCause()).thenReturn(DamageCause.FIRE_TICK);
        assertTrue(combat.processPreCustomDamage(event));

        when(event.getBukkitCause()).thenReturn(DamageCause.ENTITY_ATTACK);
        when(event.getProjectile()).thenReturn(mock(Arrow.class));
        assertTrue(combat.processPreCustomDamage(event));
    }

    @Test
    @DisplayName("a mob in none of them hits like any other")
    void plain() {
        hit(boss, player);

        assertTrue(combat.processPreCustomDamage(event));

        verify(event, never()).excludeArmorReduction();
        verify(event, never()).setKnockback(anyBoolean());
        assertFalse(combat.processCustomDamageAdapter(event));
    }

    @Test
    @DisplayName("a hit on a mob counts for what it takes in the end, and makes no sound of ours")
    void counted() {
        hit(player, boss);
        when(event.getModifiedDamage()).thenReturn(7.0);

        assertTrue(combat.processCustomDamageAdapter(event));
        combat.onDamage(event);

        verify(anima).countDamage(boss, DamageCause.ENTITY_ATTACK, source, 7.0);
        verify(event).setSoundProvider(SoundProvider.NONE);
    }

    @Test
    @DisplayName("Golem leaves the game's damage to Core, and is asked how much of each hit counts")
    void share() {
        combat.onServerLoad(mock(ServerLoadEvent.class));
        verify(anima).replaceDamage(core);

        hit(player, boss);
        when(cause.getBukkitCause()).thenReturn(DamageCause.PROJECTILE);
        when(anima.weighDamage(boss, DamageCause.PROJECTILE, source)).thenReturn(1.5);
        when(event.getShare()).thenReturn(1.5);
        assertTrue(combat.processPreCustomDamage(event));
        verify(event).setShare(1.5);
    }

    @Test
    @DisplayName("a hit that the mob blocks never becomes one")
    void blocked() {
        hit(player, boss);
        when(anima.weighDamage(boss, DamageCause.ENTITY_ATTACK, source)).thenReturn(0.0);

        assertFalse(combat.processPreCustomDamage(event));
    }

    @Test
    @DisplayName("a hit that nobody did doesn't come from the mob itself")
    void nobody() {
        hit(null, boss);
        when(source.getCausingEntity()).thenReturn(boss);
        when(source.getDamageType()).thenReturn(DamageType.GENERIC);
        final DamageSource.Builder builder = mock(DamageSource.Builder.class);
        final DamageSource bare = mock(DamageSource.class);
        when(builder.build()).thenReturn(bare);
        try (MockedStatic<DamageSource> made = mockStatic(DamageSource.class)) {
            made.when(() -> DamageSource.builder(any())).thenReturn(builder);
            combat.processPreCustomDamage(event);
        }
        verify(anima).weighDamage(boss, DamageCause.ENTITY_ATTACK, bare);
    }

    @Test
    @DisplayName("a hit by a mob counts too, so that the push of the hit follows")
    void push() {
        hit(boss, player);
        when(event.getModifiedDamage()).thenReturn(3.0);

        combat.processCustomDamageAdapter(event);

        verify(anima).countDamage(player, DamageCause.ENTITY_ATTACK, source, 3.0);
    }

    @Test
    @DisplayName("knockback resistance takes away that much of our knockback")
    void knockback() {
        final CustomKnockbackEvent knockback = mock(CustomKnockbackEvent.class);
        final AttributeInstance resistance = mock(AttributeInstance.class);
        when(knockback.getDamagee()).thenReturn(boss);
        when(boss.getAttribute(Attribute.KNOCKBACK_RESISTANCE)).thenReturn(resistance);
        when(resistance.getValue()).thenReturn(0.75);

        combat.onKnockback(knockback);

        verify(knockback).setMultiplier(0.25);
    }

    @Test
    @DisplayName("our own mobs and players are none of its business")
    void others() {
        hit(player, mock(LivingEntity.class));

        assertFalse(combat.isValid(event));
        combat.onDamage(event);
        verify(event, never()).setSoundProvider(any());
    }
}
