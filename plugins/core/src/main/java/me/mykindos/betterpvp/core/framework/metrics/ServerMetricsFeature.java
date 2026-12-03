package me.mykindos.betterpvp.core.framework.metrics;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * This server's Prometheus meters, and the load it reports to Placement every few seconds.
 */
public final class ServerMetricsFeature implements Feature {

    private final List<Listener> listeners;
    private final ServerLoadReport serverLoadReport;

    @Inject
    ServerMetricsFeature(ServerMetrics serverMetrics, ServerLoadReport serverLoadReport) {
        this.listeners = List.of(serverMetrics);
        this.serverLoadReport = serverLoadReport;
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(serverLoadReport);
    }
}
