package me.mykindos.betterpvp.core.framework.updater;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.TypedConfig;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class UpdateEventExecutorTest {

    private final UpdateEventExecutor executor = new UpdateEventExecutor(mock(Core.class), mock(TypedConfig.class));

    @Test
    void anObjectRegisteredTwiceIsScheduledOnce() {
        final Ticker ticker = new Ticker();

        // A feature may hand over one object as both a listener and a ticker
        executor.register(ticker);
        executor.register(ticker);

        assertEquals(2, executor.updateEvents.size(), "Each of its two update methods, once");
    }

    @Test
    void twoInstancesOfOneClassAreEachScheduled() {
        executor.register(new Ticker());
        executor.register(new Ticker());

        assertEquals(4, executor.updateEvents.size());
    }

    static class Ticker implements Listener {

        @UpdateEvent
        public void everyTick() {
        }

        @UpdateEvent(delay = 1000)
        public void everySecond() {
        }

    }

}
