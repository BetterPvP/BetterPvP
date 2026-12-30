package me.mykindos.betterpvp.core.framework.metrics;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * This server's Prometheus meters, the load it reports to Placement every few seconds, and the heap it gives back while
 * it is empty.
 */
public final class ServerMetricsFeature extends BaseFeature {

    @Inject
    ServerMetricsFeature(ServerMetrics serverMetrics, ServerLoadReport serverLoadReport, EmptyServerHeap emptyServerHeap) {
        listen(serverMetrics);
        listen(emptyServerHeap);
        tick(serverLoadReport);
    }
}
