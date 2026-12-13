package me.mykindos.betterpvp.core.framework.metrics;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * This server's Prometheus meters, and the load it reports to Placement every few seconds.
 */
public final class ServerMetricsFeature extends BaseFeature {

    @Inject
    ServerMetricsFeature(ServerMetrics serverMetrics, ServerLoadReport serverLoadReport) {
        listen(serverMetrics);
        tick(serverLoadReport);
    }
}
