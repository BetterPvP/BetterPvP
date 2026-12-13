package me.mykindos.betterpvp.core.effects;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.effects.events.EffectClearEvent;
import me.mykindos.betterpvp.core.effects.events.EffectExpireEvent;
import me.mykindos.betterpvp.core.effects.listeners.EffectListener;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * What happens to held effects as time passes and players die, rejoin or are cleansed.
 */
class EffectListenerTest {

    private final CountingType counting = new CountingType("Counting", false);
    private final CountingType curse = new CountingType("Curse", true);
    private final EffectContext context = mock(EffectContext.class);
    private MockedStatic<JavaPlugin> plugin;
    private ServerMock server;
    private PlayerMock target;
    private EffectManager effects;
    private EffectListener listener;

    @BeforeEach
    void setUp() throws Exception {
        server = MockBukkit.mock();
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        target = server.addPlayer();
        effects = new EffectManager(() -> context);
        final Constructor<EffectListener> constructor = EffectListener.class.getDeclaredConstructor(Core.class,
                EffectManager.class, ClientManager.class, EffectContext.class);
        constructor.setAccessible(true);
        listener = constructor.newInstance(mock(Core.class), effects, mock(ClientManager.class), context);
        server.getPluginManager().registerEvents(listener, MockBukkit.createMockPlugin());
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    void anEffectRunsOutAndSaysSo() throws InterruptedException {
        effects.addEffect(target, counting, 10_000);
        runOut(effects.getEffect(target, counting).orElseThrow());

        listener.onUpdate();

        assertFalse(effects.hasEffect(target, counting));
        assertEquals(1, server.getPluginManager().getFiredEvents().filter(EffectExpireEvent.class::isInstance).count());
        assertEquals(1, counting.expired);
        assertTrue(effects.getObjects().isEmpty(), "an entity with nothing left is dropped");
    }

    @Test
    void onlyTheStrongestEffectOfAKindTicks() {
        effects.addEffect(target, counting, 1, 10_000);
        effects.addEffect(target, counting, 3, 10_000);

        listener.onUpdate();

        assertEquals(List.of(3), counting.tickedAmplifiers);
    }

    @Test
    void aPermanentEffectWithAConditionEndsOnceItsTimeIsUpAndTheConditionHolds() throws InterruptedException {
        effects.addEffect(target, null, counting, "Stance", 1, 10_000, false, true, entity -> true);
        listener.onUpdate();
        assertTrue(effects.hasEffect(target, counting), "the condition holds, but the time isn't up yet");

        runOut(effects.getEffect(target, counting).orElseThrow());
        listener.onUpdate();
        // The condition turns the effect into an ordinary one with the shortest deadline, which then runs out
        Thread.sleep(100);
        listener.onUpdate();

        assertFalse(effects.hasEffect(target, counting));
    }

    @Test
    void anEffectOnSomeoneWhoIsGoneIsDroppedOnceItRunsOut() throws InterruptedException {
        // An effect names its entity by id, and nobody online has this one
        final Effect effect = new Effect(UUID.randomUUID().toString(), null, counting, "Gone", 1, 10_000, false, true,
                null);
        effects.addEffect(target, effect);
        runOut(effect);

        listener.onUpdate();

        assertTrue(effects.getObjects().isEmpty());
        assertEquals(0, counting.expired);
    }

    @Test
    void dyingTakesEveryEffectThatIsNotPermanent() {
        effects.addEffect(target, counting, 10_000);

        final PlayerDeathEvent death = mock(PlayerDeathEvent.class);
        when(death.getEntity()).thenReturn(target);

        listener.onDeath(death);

        assertFalse(effects.hasEffect(target, counting));
    }

    @Test
    void aClearEventCleansesNegativeEffects() {
        effects.addEffect(target, server.addPlayer(), curse, 10_000);
        effects.addEffect(target, counting, 10_000);

        listener.onEventClear(new EffectClearEvent(target));

        assertFalse(effects.hasEffect(target, curse));
        assertTrue(effects.hasEffect(target, counting));
    }

    @Test
    void rejoiningAppliesHeldEffectsAgain() {
        effects.addEffect(target, counting, 10_000);

        listener.onJoin(new PlayerJoinEvent(target, Component.empty()));

        assertEquals(2, counting.received);
    }

    // An effect's length is a deadline, and a negative one means it never ends, so it is set to the shortest real one
    private static void runOut(Effect effect) throws InterruptedException {
        effect.setLength(0);
        Thread.sleep(100);
    }

    private static final class CountingType extends EffectType {

        private final String name;
        private final boolean negative;
        private final List<Integer> tickedAmplifiers = new ArrayList<>();
        private int received;
        private int expired;

        private CountingType(String name, boolean negative) {
            this.name = name;
            this.negative = negative;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public boolean isNegative() {
            return negative;
        }

        @Override
        public void onReceive(LivingEntity livingEntity, Effect effect, EffectContext context) {
            received++;
        }

        @Override
        public void onTick(LivingEntity livingEntity, Effect effect, EffectContext context) {
            tickedAmplifiers.add(effect.getAmplifier());
        }

        @Override
        public void onExpire(LivingEntity livingEntity, Effect effect, boolean notify, EffectContext context) {
            expired++;
        }
    }
}
