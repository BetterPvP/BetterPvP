package me.mykindos.betterpvp.core.framework.updater;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UpdateEventExecutorTest {

    private final UpdateEventExecutor executor = new UpdateEventExecutor(mock(Core.class), mock(TypedConfig.class));

    @Test
    void aFeatureListenerLoadedWithItsPluginIsScheduledOnce() {
        final Ticker ticker = new Ticker();
        final BPvPPlugin plugin = mock(BPvPPlugin.class);
        when(plugin.getListeners()).thenReturn(new ArrayList<>(List.of(ticker)));

        // A feature registers its listener, then the plugin loads every listener it holds
        executor.register(ticker);
        executor.loadPlugin(plugin);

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
