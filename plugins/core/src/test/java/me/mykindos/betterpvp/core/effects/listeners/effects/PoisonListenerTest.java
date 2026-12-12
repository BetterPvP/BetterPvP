package me.mykindos.betterpvp.core.effects.listeners.effects;

import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.events.EffectReceiveEvent;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Poison hurts on a beat that quickens with its level, two damage a level, credited to whoever poisoned. It never takes
 * anyone below two health, stops once the poison is gone or the entity is, and vanilla poison deals nothing.
 */
class PoisonListenerTest {

    private final EffectManager effects = mock(EffectManager.class);
    private final DamageEventProcessor damage = mock(DamageEventProcessor.class);
    private ServerMock server;
    private WorldMock world;
    private PlayerMock poisoner;
    private PoisonListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("swamp");
        poisoner = server.addPlayer();
        listener = new PoisonListener(effects, damage);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void poisonHurtsOnceItsBeatComesRound() {
        final PlayerMock victim = poisoned(2);

        listener.tick();
        verify(damage, never()).processDamageEvent(any());

        due(victim);
        listener.tick();

        final DamageEvent hit = hits().getFirst();
        assertSame(victim, hit.getDamagee());
        assertSame(poisoner, hit.getDamager());
        assertEquals(4, hit.getDamage());
    }

    @Test
    void theBeatQuickensWithTheLevel() {
        assertEquals(1.25, EffectTypes.POISON.getInterval(1));
        assertEquals(1.0, EffectTypes.POISON.getInterval(2));
        assertEquals(0.75, EffectTypes.POISON.getInterval(5), "never faster than three quarters of a second");
    }

    @Test
    void poisonNeverTakesAnyoneBelowTwoHealth() {
        final PlayerMock victim = poisoned(3);
        victim.setHealth(5);
        due(victim);

        listener.tick();

        assertEquals(3, hits().getFirst().getDamage());
    }

    @Test
    void someoneAtTwoHealthIsSpared() {
        final PlayerMock victim = poisoned(1);
        victim.setHealth(2);
        due(victim);

        listener.tick();

        verify(damage, never()).processDamageEvent(any());
    }

    @Test
    void curedOrGoneEntitiesStopTicking() {
        final PlayerMock cured = poisoned(1);
        final LivingEntity gone = poison(world.spawn(new Location(world, 0, 64, 0), Zombie.class), 1);
        when(effects.hasEffect(cured, EffectTypes.POISON)).thenReturn(false);
        gone.remove();
        due(cured);
        due(gone);

        listener.tick();

        verify(damage, never()).processDamageEvent(any());
        assertTrue(ticking().isEmpty());
    }

    @Test
    void otherEffectsAreNotPoison() {
        final PlayerMock victim = server.addPlayer();
        final EffectType other = mock(EffectType.class);

        listener.onEffectReceive(new EffectReceiveEvent(victim, new Effect(victim.getUniqueId().toString(), null,
                other, "", 1, 10_000, false, true, null)));

        assertTrue(ticking().isEmpty());
    }

    @Test
    void vanillaPoisonDealsNothing() {
        final PlayerMock victim = server.addPlayer();
        final EntityDamageEvent poison = new EntityDamageEvent(victim, EntityDamageEvent.DamageCause.POISON,
                mock(DamageSource.class), 1);
        final EntityDamageEvent fall = new EntityDamageEvent(victim, EntityDamageEvent.DamageCause.FALL,
                mock(DamageSource.class), 1);

        listener.onPoisonDamage(poison);
        listener.onPoisonDamage(fall);

        assertTrue(poison.isCancelled());
        assertFalse(fall.isCancelled());
    }

    @Test
    @Disabled("CLANS-288: a poisoned entity at two health ends the tick for everyone after it")
    void someoneAtTwoHealthDoesNotSpareTheOthers() {
        final List<PlayerMock> victims = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            victims.add(poisoned(1));
        }
        victims.forEach(this::due);
        // The map ticks in its own order, so the first it reaches is the one left at two health
        final LivingEntity first = ticking().keySet().iterator().next();
        first.setHealth(2);

        listener.tick();

        verify(damage, times(3)).processDamageEvent(any());
    }

    private PlayerMock poisoned(int level) {
        final PlayerMock victim = server.addPlayer();
        victim.teleport(new Location(world, 0, 64, 0));
        return poison(victim, level);
    }

    private <T extends LivingEntity> T poison(T victim, int level) {
        final Effect effect = new Effect(victim.getUniqueId().toString(), poisoner, EffectTypes.POISON, "", level,
                10_000, false, true, null);
        when(effects.hasEffect(victim, EffectTypes.POISON)).thenReturn(true);
        when(effects.getEffect(victim, EffectTypes.POISON)).thenReturn(Optional.of(effect));
        listener.onEffectReceive(new EffectReceiveEvent(victim, effect));
        return victim;
    }

    private List<DamageEvent> hits() {
        final ArgumentCaptor<DamageEvent> captor = ArgumentCaptor.forClass(DamageEvent.class);
        verify(damage, atLeastOnce()).processDamageEvent(captor.capture());
        return captor.getAllValues();
    }

    // The beat runs on the wall clock, so a test brings the next one forward rather than waiting for it
    private void due(LivingEntity victim) {
        try {
            final Object data = ticking().get(victim);
            final Method setNextTick = data.getClass().getDeclaredMethod("setNextTick", long.class);
            setNextTick.setAccessible(true);
            setNextTick.invoke(data, 0L);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("PoisonListener no longer keeps a next tick", exception);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<LivingEntity, Object> ticking() {
        try {
            final Field field = PoisonListener.class.getDeclaredField("poisonTicks");
            field.setAccessible(true);
            return (Map<LivingEntity, Object>) field.get(listener);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("PoisonListener no longer keeps its ticks in poisonTicks", exception);
        }
    }
}
