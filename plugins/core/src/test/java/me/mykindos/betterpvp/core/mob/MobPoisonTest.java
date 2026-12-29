package me.mykindos.betterpvp.core.mob;

import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.MobPotionEvent;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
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
    private final MobPoison poison = new MobPoison(effects);

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        when(mob.getEntity()).thenReturn(entity);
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

    private Effect has(int level, long left) {
        final Effect effect = mock(Effect.class);
        when(effect.getAmplifier()).thenReturn(level);
        when(effect.getRemainingDuration()).thenReturn(left);
        when(effects.getEffect(target, EffectTypes.POISON, NAME)).thenReturn(Optional.of(effect));
        return effect;
    }

    @Test
    @DisplayName("is Core's own, with the same level and time")
    void ours() {
        assertTrue(give(PotionEffectType.POISON, 2, 100).isCancelled());

        verify(effects).addEffect(target, entity, EffectTypes.POISON, NAME, 2, 5000, true, false, true, null);
    }

    @Test
    @DisplayName("lasts longer when somebody has it already, and never shorter")
    void longer() {
        final Effect effect = has(2, 3000);
        give(PotionEffectType.POISON, 2, 100);
        verify(effect).setLength(5000);
        give(PotionEffectType.POISON, 1, 20);
        verify(effect).setLength(3000);

        // A stronger one takes its place
        give(PotionEffectType.POISON, 3, 100);
        verify(effects).addEffect(target, entity, EffectTypes.POISON, NAME, 3, 5000, true, false, true, null);
    }

    @Test
    @DisplayName("any other effect stays the game's")
    void others() {
        assertFalse(give(PotionEffectType.SLOWNESS, 2, 100).isCancelled());
        verifyNoInteractions(effects);
    }
}
