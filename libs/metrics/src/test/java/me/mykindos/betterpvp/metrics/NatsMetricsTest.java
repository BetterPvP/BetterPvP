package me.mykindos.betterpvp.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.nats.client.Connection;
import io.nats.client.Statistics;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Each meter reads the connection when scraped, so it follows the connection rather than a copy taken at binding. */
class NatsMetricsTest {

    private final Connection connection = mock(Connection.class);
    private final Statistics statistics = mock(Statistics.class);
    private final MeterRegistry registry = new SimpleMeterRegistry();

    @Test
    void theConnectionsCountsAreReadAtEachScrape() {
        when(connection.getStatistics()).thenReturn(statistics);
        new NatsMetrics(connection).bindTo(registry);

        when(statistics.getInMsgs()).thenReturn(12L);
        when(statistics.getOutMsgs()).thenReturn(7L);
        when(statistics.getInBytes()).thenReturn(4096L);
        when(statistics.getOutBytes()).thenReturn(512L);
        when(statistics.getDroppedCount()).thenReturn(3L);
        when(statistics.getReconnects()).thenReturn(1L);

        assertEquals(12, counter("nats.messages.in"));
        assertEquals(7, counter("nats.messages.out"));
        assertEquals(4096, counter("nats.bytes.in"));
        assertEquals(512, counter("nats.bytes.out"));
        assertEquals(3, counter("nats.messages.dropped"));
        assertEquals(1, counter("nats.reconnects"));

        when(statistics.getReconnects()).thenReturn(2L);
        assertEquals(2, counter("nats.reconnects"));
    }

    @Test
    void connectedIsOneOnlyWhileTheConnectionIsUp() {
        new NatsMetrics(connection).bindTo(registry);

        when(connection.getStatus()).thenReturn(Connection.Status.CONNECTED);
        assertEquals(1, registry.get("nats.connected").gauge().value());

        when(connection.getStatus()).thenReturn(Connection.Status.RECONNECTING);
        assertEquals(0, registry.get("nats.connected").gauge().value());
    }

    private double counter(String name) {
        return registry.get(name).functionCounter().count();
    }
}
