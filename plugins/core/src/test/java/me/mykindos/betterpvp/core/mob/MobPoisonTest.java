package me.mykindos.betterpvp.core.mob;

import dagger.Lazy;
import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.MobPotionEvent;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectContext;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.events.EffectReceiveEvent;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

@DisplayName("Poison by Golem's mobs")
class MobPoisonTest {

    private static final String NAME = "Mob poison";

    private ServerMock server;
    private EffectManager effects;
    private LivingEntity target;
    private MobPoison poison;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final EffectContext context = mock(EffectContext.class);
        // The real one, whose constructor only Dagger can reach
        effects = mock(EffectManager.class, withSettings().useConstructor((Lazy<EffectContext>) () -> context).defaultAnswer(CALLS_REAL_METHODS));
        target = server.addPlayer();
        poison = new MobPoison(effects);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    /** By a new mob each time. */
    private org.bukkit.entity.Mob give(int level, double seconds) {
        final Mob mob = mock(Mob.class);
        final org.bukkit.entity.Mob entity = mock(org.bukkit.entity.Mob.class);
        when(mob.getEntity()).thenReturn(entity);
        final MobPotionEvent event = new MobPotionEvent(mob, target, new PotionEffect(PotionEffectType.POISON, (int) (seconds * 20), level - 1, false, true));
        poison.onPotion(event);
        assertTrue(event.isCancelled(), "the game's own does nothing");
        return entity;
    }

    /** A first poison isn't given by a mob here, since showing it takes the classes of a real server. */
    private org.bukkit.entity.Mob has(int level, double seconds) {
        final org.bukkit.entity.Mob entity = mock(org.bukkit.entity.Mob.class);
        final Effect effect = new Effect(target.getUniqueId().toString(), entity, EffectTypes.POISON, NAME, level, (long) (seconds * 1000), false, true, null);
        final ConcurrentHashMap<String, List<Effect>> all = new ConcurrentHashMap<>();
        all.put(EffectTypes.POISON.getName(), new ArrayList<>(List.of(effect)));
        effects.addObject(target.getUniqueId().toString(), all);
        return entity;
    }

    /** Keeps every effect off. */
    private List<Effect> keepOff() {
        final List<Effect> kept = new ArrayList<>();
        server.getPluginManager().registerEvent(EffectReceiveEvent.class, mock(Listener.class), EventPriority.NORMAL, (listener, event) -> {
            final EffectReceiveEvent receive = (EffectReceiveEvent) event;
            receive.setCancelled(true);
            kept.add(receive.getEffect());
        }, MockBukkit.createMockPlugin());
        return kept;
    }

    private void assertHas(int level, double seconds, org.bukkit.entity.Mob by) {
        final List<Effect> all = effects.getEffects(target, EffectTypes.POISON.getClass());
        assertEquals(1, all.size());
        assertIs(all.getFirst(), level, seconds, by);
    }

    private static void assertIs(Effect effect, int level, double seconds, org.bukkit.entity.Mob by) {
        assertEquals(NAME, effect.getName());
        assertEquals(level, effect.getAmplifier());
        assertEquals(seconds, effect.getRemainingDuration() / 1000.0, 0.5);
        assertSame(by, effect.getApplier().get());
    }

    @Test
    @DisplayName("is Core's own, with the same level and time")
    void ours() {
        final List<Effect> given = keepOff();
        final org.bukkit.entity.Mob by = give(2, 5);
        assertEquals(1, given.size());
        assertSame(EffectTypes.POISON, given.getFirst().getEffectType());
        assertIs(given.getFirst(), 2, 5, by);
    }

    @ParameterizedTest(name = "level {0} for {1} s, then level {2} for {3} s")
    @DisplayName("makes way for one that does more in all")
    @CsvSource({"1, 2, 1, 10", "1, 3, 1, 5", "1, 5, 3, 5", "2, 1, 1, 10", "1, 10, 2, 9"})
    void more(int level, double seconds, int next, double length) {
        has(level, seconds);
        assertHas(next, length, give(next, length));
    }

    @ParameterizedTest(name = "level {0} for {1} s, then level {2} for {3} s")
    @DisplayName("stays when the next one does no more, or too little to put off its damage")
    @CsvSource({"1, 5, 1, 5", "1, 4, 1, 5", "2, 5, 2, 1", "2, 5, 1, 6", "1, 10, 2, 1"})
    void noMore(int level, double seconds, int next, double length) {
        final org.bukkit.entity.Mob first = has(level, seconds);
        give(next, length);
        assertHas(level, seconds, first);
    }

    @Test
    @DisplayName("stays that of the first mob when something keeps the next one off")
    void keptOff() {
        final org.bukkit.entity.Mob first = has(1, 3);
        keepOff();
        give(2, 5);
        assertHas(1, 3, first);
    }

    @Test
    @DisplayName("any other effect stays the game's")
    void others() {
        final MobPotionEvent event = new MobPotionEvent(mock(Mob.class), target, new PotionEffect(PotionEffectType.SLOWNESS, 100, 1, false, true));
        poison.onPotion(event);
        assertFalse(event.isCancelled());
        assertFalse(effects.hasEffect(target, EffectTypes.SLOWNESS));
    }
}
