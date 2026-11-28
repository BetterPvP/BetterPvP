package me.mykindos.betterpvp.core.framework.metrics;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import org.bukkit.event.Listener;

import java.util.Map;

/**
 * Tells Placement how loaded this server is, so it stops sending players here when the heap or tick time runs high.
 */
@BPvPListener
@Singleton
public class ServerLoadReport implements Listener {

    private final NetworkLayer network;
    private final ServerMetrics metrics;

    @Inject
    public ServerLoadReport(NetworkLayer network, ServerMetrics metrics) {
        this.network = network;
        this.metrics = metrics;
    }

    @UpdateEvent(delay = PlacementMessages.LOAD_INTERVAL_SECONDS * 1000L, isAsync = true)
    public void report() {
        final MessageBus bus = network.bus();
        if (!bus.isAvailable()) {
            return;
        }
        bus.publish(BusMessage.of(PlacementMessages.LOAD, Map.of(
                PlacementMessages.HEAP_USED, Long.toString(metrics.getPostGcHeapBytes()),
                PlacementMessages.HEAP_MAX, Long.toString(Runtime.getRuntime().maxMemory()),
                PlacementMessages.MSPT, Double.toString(metrics.getMspt()))));
    }
}
