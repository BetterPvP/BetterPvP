package me.mykindos.betterpvp.core.effects;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.effects.events.EffectExpireEvent;
import me.mykindos.betterpvp.core.effects.events.EffectReceiveEvent;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * How effects are held on an entity: what may be added, how a second one of a kind combines with the first, and what
 * each kind of removal takes away.
 */
class EffectManagerTest {

    private final TestType stacking = new TestType("Stacking", true, false, false);
    private final TestType single = new TestType("Single", false, false, false);
    private final TestType curse = new TestType("Curse", true, true, false);
    private final TestType seal = new TestType("Seal", true, true, true);
    private final EffectContext context = mock(EffectContext.class);
    private MockedStatic<JavaPlugin> plugin;
    private ServerMock server;
    private PlayerMock target;
    private EffectManager effects;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        target = server.addPlayer();
        effects = new EffectManager(() -> context);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    void anAddedEffectIsHeldWithItsDuration() {
        effects.addEffect(target, stacking, 2, 10_000);

        assertTrue(effects.hasEffect(target, stacking));
        assertEquals(2, effects.getEffect(target, stacking).orElseThrow().getAmplifier());
        final long duration = effects.getDuration(target, stacking);
        assertTrue(duration > 9_000 && duration <= 10_050, "duration " + duration);
        assertEquals(1, stacking.received);
    }

    @Test
    void aCancelledEffectIsNotAdded() {
        // A listener class here would be picked up by the effects feature's scan of this package, so it is a mock
        server.getPluginManager().registerEvent(EffectReceiveEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (listener, event) -> ((EffectReceiveEvent) event).setCancelled(true), MockBukkit.createMockPlugin());

        effects.addEffect(target, stacking, 10_000);

        assertFalse(effects.hasEffect(target, stacking));
        assertEquals(0, stacking.received);
    }

    @Test
    void aDeadTargetGetsNoEffect() {
        target.setHealth(0);

        effects.addEffect(target, stacking, 10_000);

        assertFalse(effects.hasEffect(target, stacking));
    }

    @Test
    void stackingEffectsAddUpAndTheStrongestCounts() {
        effects.addEffect(target, stacking, 1, 10_000);
        effects.addEffect(target, stacking, 3, 10_000);

        assertEquals(2, effects.getAllEffects(target.getUniqueId()).size());
        assertEquals(3, effects.getEffect(target, stacking).orElseThrow().getAmplifier());
    }

    @Test
    void anEffectThatCannotStackReplacesTheEarlierOne() {
        effects.addEffect(target, single, 3, 10_000);
        effects.addEffect(target, single, 1, 10_000);

        assertEquals(1, effects.getAllEffects(target.getUniqueId()).size());
        assertEquals(1, effects.getEffect(target, single).orElseThrow().getAmplifier());
        assertEquals(1, expiries());
    }

    @Test
    void overwritingByNameUpdatesTheEffectInsteadOfAddingOne() {
        effects.addEffect(target, stacking, "Skill", 1, 1_000);
        effects.addEffect(target, stacking, "Skill", 4, 20_000, true);

        assertEquals(1, effects.getAllEffects(target.getUniqueId()).size());
        assertEquals(4, effects.getEffect(target, stacking, "Skill").orElseThrow().getAmplifier());
        assertTrue(effects.getDuration(target, stacking) > 19_000);
    }

    @Test
    void removingAKindTakesEveryEffectOfItAndSaysSo() {
        effects.addEffect(target, stacking, 10_000);
        effects.addEffect(target, stacking, 10_000);

        effects.removeEffect(target, stacking);

        assertFalse(effects.hasEffect(target, stacking));
        assertEquals(2, expiries());
    }

    @Test
    void removingByNameLeavesTheOthersOfTheKind() {
        effects.addEffect(target, stacking, "First", 1, 10_000);
        effects.addEffect(target, stacking, "Second", 1, 10_000);

        effects.removeEffect(target, stacking, "first");

        assertFalse(effects.hasEffect(target, stacking, "First"));
        assertTrue(effects.hasEffect(target, stacking, "Second"));
    }

    @Test
    void removingEverythingKeepsPermanentEffectsAndProtection() {
        effects.addEffect(target, stacking, 10_000);
        effects.addEffect(target, null, curse, "Forever", 1, 10_000, false, true);
        effects.addEffect(target, EffectTypes.PROTECTION, 10_000);

        effects.removeAllEffects(target);

        assertFalse(effects.hasEffect(target, stacking));
        assertTrue(effects.hasEffect(target, curse));
        assertTrue(effects.hasEffect(target, EffectTypes.PROTECTION));
    }

    @Test
    void cleansingTakesNegativeEffectsButNotSealedOrSelfInflictedOnesAndPutsOutFire() {
        final PlayerMock enemy = server.addPlayer();
        effects.addEffect(target, enemy, curse, 10_000);
        effects.addEffect(target, target, curse, "Own", 1, 10_000);
        effects.addEffect(target, enemy, seal, 10_000);
        effects.addEffect(target, enemy, stacking, 10_000);
        target.setFireTicks(100);

        effects.removeNegativeEffects(target);

        assertEquals(Set.of("Own"), names(effects.getAllEffects(target.getUniqueId()), curse));
        assertTrue(effects.hasEffect(target, seal));
        assertTrue(effects.hasEffect(target, stacking));
        assertEquals(0, target.getFireTicks());
    }

    @Test
    void theEntitiesWithEffectsAreTheOnesStillAround() {
        final PlayerMock other = server.addPlayer();
        effects.addEffect(target, stacking, 10_000);
        effects.addEffect(other, stacking, 10_000);

        assertEquals(Set.<LivingEntity>of(target, other), effects.getAllEntitiesWithEffects());
    }

    @Test
    void nothingIsHeldForNobody() {
        assertFalse(effects.hasEffect(null, stacking));
        assertEquals(List.of(), effects.getEffects(null, TestType.class));
        assertEquals(0, effects.getDuration(target, stacking));
    }

    private long expiries() {
        return server.getPluginManager().getFiredEvents().filter(EffectExpireEvent.class::isInstance).count();
    }

    private static Set<String> names(List<Effect> held, EffectType type) {
        return held.stream().filter(effect -> effect.getEffectType() == type).map(Effect::getName)
                .collect(Collectors.toSet());
    }

    private static final class TestType extends EffectType {

        private final String name;
        private final boolean stacks;
        private final boolean negative;
        private final boolean manual;
        private int received;

        private TestType(String name, boolean stacks, boolean negative, boolean manual) {
            this.name = name;
            this.stacks = stacks;
            this.negative = negative;
            this.manual = manual;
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
        public boolean canStack() {
            return stacks;
        }

        @Override
        public boolean mustBeManuallyRemoved() {
            return manual;
        }

        @Override
        public void onReceive(LivingEntity livingEntity, Effect effect, EffectContext context) {
            received++;
        }
    }
}
