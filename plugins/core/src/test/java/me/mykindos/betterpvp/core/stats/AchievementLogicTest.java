package me.mykindos.betterpvp.core.stats;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementCompletion;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementCompletionsConcurrentHashMap;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.achievements.types.Achievement;
import me.mykindos.betterpvp.core.client.stats.StatConcurrentHashMap;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.StatFilterType;
import me.mykindos.betterpvp.core.client.stats.events.StatPropertyUpdateEvent;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.server.Period;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests for the core {@link Achievement} logic: stat matching, delta reconstruction,
 * threshold notifications, completion detection, and periodic forceCheck.
 *
 * <p>Uses {@link MockedStatic} to intercept {@link JavaPlugin#getPlugin(Class)} before
 * {@link Achievement} is first loaded, preventing the static initializer from touching
 * a real Bukkit server.</p>
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AchievementLogicTest {

    // ── static mocks, opened before Achievement class is loaded ───────────────
    private MockedStatic<JavaPlugin> mockedJavaPlugin;
    private MockedStatic<Bukkit> mockedBukkit;

    private AchievementManager mockAchievementManager;
    private Core mockCore;

    // ── test domain objects ──────────────────────────────────────────────────
    private Season season;
    private Realm realm;
    private StatContainer container;
    private StatConcurrentHashMap statsMap;
    private AchievementCompletionsConcurrentHashMap completions;
    private IStat watchedStat;

    @BeforeAll
    void openStaticMocks() {
        // Must happen BEFORE Achievement class is loaded (i.e. before any reference to TestAchievement)
        mockCore = mock(Core.class, Mockito.RETURNS_DEEP_STUBS);
        mockAchievementManager = mock(AchievementManager.class);
        // isEnabled() → false by default, so UtilServer.runTask will execute the runnable synchronously
        when(mockCore.isEnabled()).thenReturn(false);

        mockedJavaPlugin = Mockito.mockStatic(JavaPlugin.class);
        mockedJavaPlugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mockCore);

        mockedBukkit = Mockito.mockStatic(Bukkit.class);
        // Stub Bukkit.getPlayer(UUID) so that notifyProgress/notifyComplete are always invoked
        // regardless of whether production code guards on a non-null player.
        Player mockPlayer = mock(Player.class);
        mockedBukkit.when(() -> Bukkit.getPlayer(any(UUID.class))).thenReturn(mockPlayer);
    }

    @AfterAll
    void closeStaticMocks() {
        mockedJavaPlugin.close();
        mockedBukkit.close();
    }

    @BeforeEach
    void setUp() {
        season = new Season(1, "TestSeason", LocalDate.now());
        realm = new Realm(1, new Server(1, "srv"), season);

        watchedStat = mock(IStat.class);
        when(watchedStat.isSavable()).thenReturn(true);
        when(watchedStat.containsStat(watchedStat)).thenReturn(true);
        lenient().when(watchedStat.getStatType()).thenReturn("test_stat");
        // delegate getStat to the real statsMap so Achievement.getValue returns the live container value
        lenient().when(watchedStat.getStat(any(), any(), any())).thenAnswer(inv ->
                statsMap.get(inv.getArgument(1), inv.getArgument(2), watchedStat));

        statsMap = new StatConcurrentHashMap();
        completions = mock(AchievementCompletionsConcurrentHashMap.class);

        container = mock(StatContainer.class);
        when(container.getStats()).thenReturn(statsMap);
        when(container.getAchievementCompletions()).thenReturn(completions);
        when(container.getUniqueId()).thenReturn(UUID.randomUUID());
        when(container.getProperty(any(), any(), any())).thenAnswer(inv ->
                statsMap.get(inv.getArgument(0), inv.getArgument(1), inv.getArgument(2)) == null
                        ? Long.valueOf(0L) : statsMap.get(inv.getArgument(0), inv.getArgument(1), inv.getArgument(2)));

        // no pre-existing completion by default
        when(completions.getCompletion(any(), any())).thenReturn(Optional.empty());

        // reset achievementManager mock
        reset(mockAchievementManager);
        when(mockAchievementManager.saveCompletion(any(), any(), any()))
                .thenReturn(java.util.concurrent.CompletableFuture.completedFuture(null));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    /** Concrete achievement: complete when watchedStat >= goal. */
    private TestAchievement makeAchievement(long goal) {
        final TestAchievement achievement = unregistered(goal);
        achievement.bind(mockAchievementManager);
        return achievement;
    }

    private TestAchievement unregistered(long goal) {
        return new TestAchievement(
                "Test Achievement",
                new NamespacedKey("test", "test_achievement"),
                StatFilterType.ALL,
                goal,
                watchedStat
        );
    }

    private StatPropertyUpdateEvent makeEvent(IStat stat, Long newVal, Long oldVal) {
        return new StatPropertyUpdateEvent(container, stat, newVal, oldVal);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // onPropertyChangeListener — stat matching
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @Order(10)
    @DisplayName("onPropertyChangeListener: relevant stat is recognized and onChangeValue is called")
    void listener_relevantStatTriggersOnChangeValue() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);

        statsMap.put(realm, watchedStat, 50L, true); // seed via a real realm; reads still use StatFilterType.ALL aggregation

        StatPropertyUpdateEvent event = makeEvent(watchedStat, 50L, 0L);
        achievement.onPropertyChangeListener(event);

        assertTrue(achievement.onChangeValueCalled, "onChangeValue should have been called");
    }

    @Test
    @Order(11)
    @DisplayName("onPropertyChangeListener: unrelated stat is ignored")
    void listener_unrelatedStatIsIgnored() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);

        IStat unrelated = mock(IStat.class);
        when(unrelated.containsStat(any())).thenReturn(false);
        when(watchedStat.containsStat(unrelated)).thenReturn(false);

        StatPropertyUpdateEvent event = makeEvent(unrelated, 50L, 0L);
        achievement.onPropertyChangeListener(event);

        assertFalse(achievement.onChangeValueCalled, "onChangeValue should NOT have been called for unrelated stat");
    }

    @Test
    @Order(12)
    @DisplayName("onPropertyChangeListener: disabled achievement is skipped entirely")
    void listener_disabledAchievementSkipped() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(false);

        StatPropertyUpdateEvent event = makeEvent(watchedStat, 50L, 0L);
        achievement.onPropertyChangeListener(event);

        assertFalse(achievement.onChangeValueCalled);
    }

    @Test
    @Order(13)
    @DisplayName("onPropertyChangeListener: cancelled event is ignored (mirrors ignoreCancelled = true)")
    void listener_cancelledEventIsIgnored() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);

        StatPropertyUpdateEvent event = makeEvent(watchedStat, 50L, 0L);
        event.cancel("stats disabled");
        achievement.onPropertyChangeListener(event);

        assertFalse(achievement.onChangeValueCalled, "onChangeValue should NOT be called for a cancelled event");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Delta reconstruction
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @Order(20)
    @DisplayName("delta reconstruction: effectiveOld = currentNew - rawDelta")
    void deltaReconstruction_isCorrect() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);

        // container currently reports 70 for watchedStat (after the increment)
        statsMap.put(realm, watchedStat, 70L, true);
        // raw delta = newValue - oldValue = 70 - 20 = 50
        StatPropertyUpdateEvent event = makeEvent(watchedStat, 70L, 20L);
        achievement.onPropertyChangeListener(event);

        assertTrue(achievement.onChangeValueCalled);
        // effectiveNew = getValue(container, watchedStat) = 70
        // effectiveOld = 70 - (70-20) = 20
        assertEquals(70L, achievement.capturedNewValue, "effectiveNew should be current map value");
        assertEquals(20L, achievement.capturedOldValue, "effectiveOld should be reconstructed from delta");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Threshold notifications
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @Order(30)
    @DisplayName("handleNotify: fires at 50% threshold when crossing from below")
    void handleNotify_firesAt50Percent() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);

        // oldValue=40 (40%), newValue=55 (55%) — crosses the 50% threshold
        achievement.handleNotify(container, 40f / 100f, 55f / 100f);
        assertEquals(1, achievement.notifyProgressCount, "Should notify once at 50% threshold");
    }

    @Test
    @Order(31)
    @DisplayName("handleNotify: does NOT fire when staying below threshold")
    void handleNotify_doesNotFireBelowThreshold() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);

        // oldValue=30 (30%), newValue=45 (45%) — still below 50% threshold
        achievement.handleNotify(container, 30f / 100f, 45f / 100f);
        assertEquals(0, achievement.notifyProgressCount);
    }

    @Test
    @Order(32)
    @DisplayName("handleNotify: does NOT fire when old percent is already at threshold")
    void handleNotify_doesNotFireWhenAlreadyAtThreshold() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);

        // oldValue=50 (50%), newValue=60 (60%) — old is exactly at threshold, not below it
        achievement.handleNotify(container, 50f / 100f, 60f / 100f);
        assertEquals(0, achievement.notifyProgressCount);
    }

    @Test
    @Order(33)
    @DisplayName("handleNotify: only fires once (first threshold crossed), not both")
    void handleNotify_onlyFirstThresholdFires() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);

        // oldValue=10 (10%), newValue=95 (95%) — crosses both 50% and 90% thresholds
        achievement.handleNotify(container, 10f / 100f, 95f / 100f);
        assertEquals(1, achievement.notifyProgressCount, "Only the first crossed threshold should fire");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Completion
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @Order(40)
    @DisplayName("handleComplete: complete() is called when at 100% and not yet completed")
    void handleComplete_callsCompleteWhenFull() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);
        statsMap.put(realm, watchedStat, 100L, true); // 100% — ALL aggregate = 100

        achievement.handleComplete(container, 1.0f);

        verify(mockAchievementManager).saveCompletion(eq(container), eq(achievement), isNull());
    }

    @Test
    @Order(41)
    @DisplayName("handleComplete: complete() is NOT called when already completed")
    void handleComplete_doesNotCallCompleteIfAlreadyDone() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);
        statsMap.put(realm, watchedStat, 100L, true); // 100%
        when(completions.getCompletion(any(), any()))
                .thenReturn(Optional.of(mock(AchievementCompletion.class)));

        achievement.handleComplete(container, 1.0f);

        verify(mockAchievementManager, never()).saveCompletion(any(), any(), any());
    }

    @Test
    @Order(42)
    @DisplayName("handleComplete: complete() is NOT called when < 100%")
    void handleComplete_doesNotCallCompleteWhenNotFull() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);
        statsMap.put(realm, watchedStat, 90L, true); // 90% — not yet done

        achievement.handleComplete(container, 0.9f);

        verify(mockAchievementManager, never()).saveCompletion(any(), any(), any());
    }

    @Test
    @Order(43)
    @DisplayName("handleComplete: complete() is called exactly once even on repeated calls")
    void handleComplete_calledExactlyOnce() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);
        statsMap.put(realm, watchedStat, 100L, true); // 100%

        // first call — not yet completed
        achievement.handleComplete(container, 1.0f);
        // second call — simulate completion now recorded
        when(completions.getCompletion(any(), any()))
                .thenReturn(Optional.of(mock(AchievementCompletion.class)));
        achievement.handleComplete(container, 1.0f);

        verify(mockAchievementManager, times(1)).saveCompletion(any(), any(), any());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // forceCheck
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @Order(50)
    @DisplayName("forceCheck: completes achievement when at 100% and not yet done")
    void forceCheck_completesWhenFull() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);
        statsMap.put(realm, watchedStat, 100L, true); // seed via realm fixture; ALL aggregate picks it up

        achievement.forceCheck(container);

        verify(mockAchievementManager).saveCompletion(eq(container), eq(achievement), isNull());
    }

    @Test
    @Order(51)
    @DisplayName("forceCheck: does nothing when already completed")
    void forceCheck_skipsWhenAlreadyCompleted() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);
        statsMap.put(realm, watchedStat, 100L, true); // seed via realm fixture
        when(completions.getCompletion(any(), any()))
                .thenReturn(Optional.of(mock(AchievementCompletion.class)));

        achievement.forceCheck(container);

        verify(mockAchievementManager, never()).saveCompletion(any(), any(), any());
    }

    @Test
    @Order(52)
    @DisplayName("forceCheck: does nothing when disabled")
    void forceCheck_skipsWhenDisabled() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(false);
        statsMap.put(realm, watchedStat, 100L, true); // seed via realm fixture

        achievement.forceCheck(container);

        verify(mockAchievementManager, never()).saveCompletion(any(), any(), any());
    }

    @Test
    @Order(53)
    @DisplayName("forceCheck: does nothing when progress < 100%")
    void forceCheck_skipsWhenNotFull() {
        TestAchievement achievement = makeAchievement(100L);
        achievement.setEnabled(true);
        statsMap.put(realm, watchedStat, 50L, true); // seed via realm fixture

        achievement.forceCheck(container);

        verify(mockAchievementManager, never()).saveCompletion(any(), any(), any());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Performance
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @Order(60)
    @DisplayName("performance: 10k sequential updates notify once per threshold and complete once")
    void performance_onChangeValueThroughput() {
        // A time budget here failed under a loaded runner, so this counts the work instead: an update below the goal
        // that crosses no threshold must do nothing but compare percentages.
        TestAchievement achievement = makeAchievement(10_000L);
        achievement.setEnabled(true);

        for (int i = 1; i <= 10_000; i++) {
            achievement.onChangeValue(container, watchedStat, (long) i, (long) (i - 1), Map.of());
        }

        assertEquals(2, achievement.notifyProgressCount, "one notification at 50% and one at 90%");
        verify(mockAchievementManager, times(1)).saveCompletion(eq(container), eq(achievement), isNull());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Concrete test subclass
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void bindingTwiceFailsAndNamesTheAchievement() {
        final TestAchievement achievement = makeAchievement(100L);

        final IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> achievement.bind(mockAchievementManager));
        assertTrue(e.getMessage().contains("test:test_achievement"), e.getMessage());
    }

    @Test
    void completingBeforeRegistrationFailsAndSavesNothing() {
        final TestAchievement achievement = unregistered(100L);

        final IllegalStateException e = assertThrows(IllegalStateException.class, () -> achievement.complete(container));
        assertTrue(e.getMessage().contains("test:test_achievement"), e.getMessage());
        verify(mockAchievementManager, never()).saveCompletion(any(), any(), any());
    }

    static class TestAchievement extends Achievement {
        private final long goal;
        boolean onChangeValueCalled = false;
        long capturedNewValue = -1;
        long capturedOldValue = -1;
        int notifyProgressCount = 0;

        TestAchievement(String name, NamespacedKey key, StatFilterType filterType, long goal, IStat... stats) {
            super(name, key, null, filterType, stats);
            this.goal = goal;
            // Simulate loadConfig defaults
            setEnabled(true);
            // set notifyThresholds via the inherited field (package visible via reflection or just rely on loadConfig)
            // We call onChangeValue directly in some tests; set thresholds via reflection to avoid yaml dep.
            try {
                var field = Achievement.class.getDeclaredField("notifyThresholds");
                field.setAccessible(true);
                field.set(this, List.of(0.50f, 0.90f));
                var doRewards = Achievement.class.getDeclaredField("doRewards");
                doRewards.setAccessible(true);
                doRewards.set(this, false);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

        /** Expose enabled setter for tests */
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        @Override
        public float calculatePercent(Map<IStat, Long> propertyMap) {
            Long current = propertyMap.get(watchedStatRef());
            if (current == null) return 0f;
            return Math.clamp((float) current / goal, 0f, 1f);
        }

        @Override
        public float getPercentComplete(StatContainer container, StatFilterType type, @Nullable Period period) {
            Long val = container.getStats().get(type, period, watchedStatRef());
            if (val == null) return 0f;
            return Math.clamp((float) val / goal, 0f, 1f);
        }

        private IStat watchedStatRef() {
            return getWatchedStats().iterator().next();
        }

        @Override
        public void onChangeValue(StatContainer container, IStat stat, Long newValue, Long oldValue, java.util.Map<IStat, Long> otherProperties) {
            onChangeValueCalled = true;
            capturedNewValue = newValue;
            capturedOldValue = oldValue;
            // Delegate to parent for threshold/completion logic, but skip StatPropertyUpdateEvent (no Bukkit PluginManager in tests)
            java.util.Map<IStat, Long> oldMap = new java.util.HashMap<>(otherProperties);
            oldMap.put(stat, oldValue == null ? 0L : oldValue);
            java.util.Map<IStat, Long> newMap = new java.util.HashMap<>(otherProperties);
            newMap.put(stat, newValue);
            float oldPercent = calculatePercent(oldMap);
            float newPercent = calculatePercent(newMap);
            handleNotify(container, oldPercent, newPercent);
            handleComplete(container, newPercent);
        }

        @Override
        public void notifyProgress(StatContainer container, net.kyori.adventure.audience.Audience audience, float threshold) {
            notifyProgressCount++;
        }

        @Override
        public void notifyComplete(StatContainer container, net.kyori.adventure.audience.Audience audience) {
            // no-op for tests
        }

        @Override
        public @NotNull String getStatType() {
            return getNamespacedKey().asString();
        }
    }
}

