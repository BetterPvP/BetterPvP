package me.mykindos.betterpvp.core.mob;

import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.MobPotionEvent;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.events.EffectReceiveEvent;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.ArgumentCaptor;

import java.lang.ref.WeakReference;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("Poison by Golem's mobs")
class MobPoisonTest {

    private static final String NAME = "Mob poison";

    private final EffectManager effects = mock(EffectManager.class);
    private final Mob mob = mock(Mob.class);
    private final org.bukkit.entity.Mob entity = mock(org.bukkit.entity.Mob.class);
    private final LivingEntity target = mock(LivingEntity.class);
    private final EffectReceiveEvent given = mock(EffectReceiveEvent.class);
    private final MobPoison poison = new MobPoison(effects);

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        when(mob.getEntity()).thenReturn(entity);
        when(effects.addEffect(any(), any(), any(), any(), anyInt(), anyLong(), anyBoolean(), anyBoolean(), anyBoolean(), any())).thenReturn(given);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private MobPotionEvent give(PotionEffectType type, int level, int ticks) {
        final MobPotionEvent event = new MobPotionEvent(mob, target, new PotionEffect(type, ticks, level - 1, false, true));
        poison.onPotion(event);
        return event;
    }

    /** @param ago how long ago they got it, in milliseconds */
    private Effect has(int level, long left, long ago) {
        final Effect effect = mock(Effect.class);
        when(effect.getAmplifier()).thenReturn(level);
        when(effect.getRemainingDuration()).thenReturn(left);
        when(effect.getRawLength()).thenReturn(left + ago);
        when(effects.getEffect(target, EffectTypes.POISON, NAME)).thenReturn(Optional.of(effect));
        return effect;
    }

    private void verifyGiven(int times, int level, long length) {
        verify(effects, times(times)).addEffect(target, entity, EffectTypes.POISON, NAME, level, length, true, false, true, null);
    }

    @Test
    @DisplayName("is Core's own, with the same level and time")
    void ours() {
        assertTrue(give(PotionEffectType.POISON, 2, 100).isCancelled());

        verifyGiven(1, 2, 5000);
    }

    @Test
    @DisplayName("is given anew once it did damage, by whoever hit last")
    void renewed() {
        final Effect effect = has(1, 3000, 1300);
        give(PotionEffectType.POISON, 1, 100);
        verifyGiven(1, 1, 5000);
        final ArgumentCaptor<WeakReference<LivingEntity>> applier = ArgumentCaptor.captor();
        verify(effect).setApplier(applier.capture());
        assertSame(entity, applier.getValue().get());
    }

    @Test
    @DisplayName("isn't given anew before its next damage, which that would put off")
    void waits() {
        has(1, 3000, 1200);
        give(PotionEffectType.POISON, 1, 100);
        verifyGiven(0, 1, 5000);
    }

    @Test
    @DisplayName("never gets shorter or weaker, and a weaker one doesn't prolong it")
    void stronger() {
        final Effect effect = has(2, 3000, 2000);
        give(PotionEffectType.POISON, 2, 20);
        give(PotionEffectType.POISON, 1, 200);
        verify(effects, never()).addEffect(any(), any(), any(), any(), anyInt(), anyLong(), anyBoolean(), anyBoolean(), anyBoolean(), any());
        verify(effect, never()).setLength(anyLong());

        give(PotionEffectType.POISON, 3, 100);
        verifyGiven(1, 3, 5000);
    }

    @Test
    @DisplayName("stays that of the first mob when something keeps the new one off")
    void keptOff() {
        when(given.isCancelled()).thenReturn(true);
        final Effect effect = has(1, 3000, 1300);
        give(PotionEffectType.POISON, 1, 100);
        verify(effect, never()).setApplier(any());
    }

    @Test
    @DisplayName("any other effect stays the game's")
    void others() {
        assertFalse(give(PotionEffectType.SLOWNESS, 2, 100).isCancelled());
        verifyNoInteractions(effects);
    }
}
