package me.mykindos.betterpvp.core.mob;

import dev.brauw.golem.api.mob.Mob;
import me.mykindos.betterpvp.core.combat.data.SoundProvider;
import me.mykindos.betterpvp.core.combat.events.CustomKnockbackEvent;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Hits on and by Golem's mobs")
class MobCombatTest {

    private final Mobs mobs = mock(Mobs.class);
    private final Mob mob = mock(Mob.class);
    private final LivingEntity boss = mock(LivingEntity.class);
    private final Player player = mock(Player.class);
    private final DamageEvent event = mock(DamageEvent.class);
    private final MobCombat combat = new MobCombat(mobs, mock(DamageEventProcessor.class));

    @BeforeEach
    void setUp() {
        when(mobs.find(any())).thenReturn(Optional.empty());
        when(mobs.find(boss)).thenReturn(Optional.of(mob));
    }

    private void hit(LivingEntity damager, LivingEntity damagee) {
        when(event.getDamager()).thenReturn(damager);
        when(event.getDamagee()).thenReturn(damagee);
        when(event.getLivingDamagee()).thenReturn(damagee);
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
    @DisplayName("a mob in none of them hits like any other")
    void plain() {
        hit(boss, player);

        assertTrue(combat.processPreCustomDamage(event));

        verify(event, never()).excludeArmorReduction();
        verify(event, never()).setKnockback(anyBoolean());
        assertFalse(combat.processCustomDamageAdapter(event));
    }

    @Test
    @DisplayName("a mob goes after the player who hurts it, and makes no sound of ours")
    void threat() {
        hit(player, boss);
        when(event.getDamage()).thenReturn(7.0);

        assertTrue(combat.processCustomDamageAdapter(event));
        combat.onDamage(event);

        verify(mob).addThreat(player, 7.0);
        verify(event).setSoundProvider(SoundProvider.NONE);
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
