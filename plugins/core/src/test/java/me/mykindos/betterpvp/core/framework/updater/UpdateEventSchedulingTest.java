package me.mykindos.betterpvp.core.framework.updater;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.TypedConfig;
import org.bukkit.Bukkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * When {@link UpdateEvent} methods run once the executor's timer is going: every ticker with the same delay shares one
 * schedule, the first pass for a delay only starts its clock, and a sync ticker runs on the tick after it is due. The
 * timer's first pass is tick 1.
 */
class UpdateEventSchedulingTest {

    private ServerMock server;
    private UpdateEventExecutor executor;
    private TypedConfig<UpdaterConfig> config;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        server = MockBukkit.mock();
        final Core core = mock(Core.class);
        when(core.isEnabled()).thenReturn(true);
        when(core.getName()).thenReturn("Core");
        config = mock(TypedConfig.class);
        when(config.get()).thenReturn(new UpdaterConfig(false));
        executor = new UpdateEventExecutor(core, config);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A ticker runs once per interval: the timer's first pass starts the clock, and a sync ticker runs the tick after it is due")
    void aTickerRunsOncePerInterval() {
        final Recorder recorder = new Recorder();
        executor.register(recorder);
        executor.initialize();

        server.getScheduler().performTicks(12);

        assertEquals(List.of(6, 10), recorder.everyFourTicks);
        assertEquals(List.of(3, 4, 5, 6, 7, 8, 9, 10, 11, 12), recorder.everyTick);
    }

    @Test
    @DisplayName("Tickers with the same delay share a clock, so one registered later runs in step with the first")
    void tickersWithTheSameDelayShareAClock() {
        final Recorder first = new Recorder();
        executor.register(first);
        executor.initialize();
        server.getScheduler().performTicks(5);

        final Recorder later = new Recorder();
        executor.register(later);
        server.getScheduler().performTicks(7);

        assertEquals(List.of(6, 10), first.everyFourTicks);
        assertEquals(List.of(10), later.everyFourTicks);
    }

    @Test
    @DisplayName("On a server keeping up, allowing rollover doesn't change when tickers run")
    void rolloverMakesNoDifferenceWithoutLag() {
        when(config.get()).thenReturn(new UpdaterConfig(true));
        final Recorder recorder = new Recorder();
        executor.register(recorder);
        executor.initialize();

        server.getScheduler().performTicks(12);

        assertEquals(List.of(6, 10), recorder.everyFourTicks);
    }

    @Test
    @DisplayName("Without rollover, a ticker that fell behind runs once and skips the intervals it missed")
    void withoutRolloverALateTickerSkipsWhatItMissed() {
        final Recorder recorder = new Recorder();
        executor.register(recorder);

        executor.runDue(1);
        executor.runDue(17);
        executor.runDue(18);
        executor.runDue(19);
        server.getScheduler().performOneTick();

        assertEquals(1, recorder.everyFourTicks.size());
    }

    @Test
    @DisplayName("With rollover, a ticker that fell behind runs again on each pass until it has caught up")
    void withRolloverALateTickerCatchesUp() {
        when(config.get()).thenReturn(new UpdaterConfig(true));
        final Recorder recorder = new Recorder();
        executor.register(recorder);

        // By tick 17 it was due at 5, 9, 13 and 17, so the passes at 17 to 20 run one each and it's caught up
        executor.runDue(1);
        executor.runDue(17);
        executor.runDue(18);
        executor.runDue(19);
        executor.runDue(20);
        server.getScheduler().performOneTick();

        assertEquals(4, recorder.everyFourTicks.size());
    }

    @Test
    @DisplayName("Higher priority tickers are called first within a tick")
    void higherPriorityRunsFirst() {
        final List<String> order = new CopyOnWriteArrayList<>();
        executor.register(new Prioritised(order));
        executor.sort();
        executor.initialize();

        server.getScheduler().performTicks(3);

        assertEquals(List.of("high", "low"), order);
    }

    @Test
    @DisplayName("A ticker that throws is logged, and the others keep running")
    void aThrowingTickerDoesNotStopTheOthers() {
        final Recorder recorder = new Recorder();
        executor.register(new Throwing());
        executor.register(recorder);
        executor.initialize();

        server.getScheduler().performTicks(4);

        assertEquals(List.of(3, 4), recorder.everyTick);
    }

    @Test
    @DisplayName("An async ticker runs off the main thread")
    void anAsyncTickerRunsOffTheMainThread() throws InterruptedException {
        final Async async = new Async();
        executor.register(async);
        executor.initialize();

        server.getScheduler().performTicks(2);

        assertTrue(async.ran.await(5, TimeUnit.SECONDS));
        assertNotEquals(Thread.currentThread(), async.thread);
    }

    public static class Recorder {

        final List<Integer> everyTick = new CopyOnWriteArrayList<>();
        final List<Integer> everyFourTicks = new CopyOnWriteArrayList<>();

        @UpdateEvent
        public void tick() {
            everyTick.add(Bukkit.getCurrentTick());
        }

        @UpdateEvent(delay = 200)
        public void slow() {
            everyFourTicks.add(Bukkit.getCurrentTick());
        }
    }

    public static class Prioritised {

        private final List<String> order;

        Prioritised(List<String> order) {
            this.order = order;
        }

        @UpdateEvent(priority = 1)
        public void low() {
            order.add("low");
        }

        @UpdateEvent(priority = 5)
        public void high() {
            order.add("high");
        }
    }

    public static class Throwing {

        @UpdateEvent
        public void fail() {
            throw new IllegalStateException("broken ticker");
        }
    }

    public static class Async {

        final CountDownLatch ran = new CountDownLatch(1);
        volatile Thread thread;

        @UpdateEvent(isAsync = true)
        public void work() {
            thread = Thread.currentThread();
            ran.countDown();
        }
    }
}
