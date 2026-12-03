package me.mykindos.betterpvp.placement;

import io.nats.client.Connection;
import io.nats.client.Dispatcher;
import io.nats.client.Message;
import lombok.Value;
import lombok.extern.java.Log;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import me.mykindos.betterpvp.network.protocol.Subjects;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.logging.Level;

/**
 * The last {@link PlacementMessages#LOAD} report of each server, held against the {@link Thresholds}. Every Placement
 * replica hears every report.
 */
@Log
public class ReportedServerLoads implements ServerLoads, AutoCloseable {

    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final Map<String, Report> reports = new ConcurrentHashMap<>();
    private final Thresholds thresholds;
    private final LongSupplier clock;
    private Connection connection;
    private Dispatcher dispatcher;

    /**
     * @param clock epoch milliseconds
     */
    public ReportedServerLoads(Thresholds thresholds, LongSupplier clock) {
        this.thresholds = thresholds;
        this.clock = clock;
    }

    public void start(Connection connection, String prefix) {
        this.connection = connection;
        dispatcher = connection.createDispatcher(this::onMessage);
        dispatcher.subscribe(Subjects.bus(prefix, PlacementMessages.LOAD));
    }

    @Override
    public Fullness fullness(String server) {
        final Report report = reports.get(server);
        if (report == null || clock.getAsLong() - report.getReceived() > thresholds.getReportTtl().toMillis()) {
            return Fullness.OPEN;
        }
        return report.getFullness();
    }

    /** Takes a server's report, with the keys {@link PlacementMessages#LOAD} carries. */
    public void record(String server, Map<String, String> payload) {
        final long heapUsed = Long.parseLong(payload.getOrDefault(PlacementMessages.HEAP_USED, "0"));
        final long heapMax = Long.parseLong(payload.getOrDefault(PlacementMessages.HEAP_MAX, "0"));
        final double mspt = Double.parseDouble(payload.getOrDefault(PlacementMessages.MSPT, "0"));
        final double heap = heapMax > 0 ? (double) heapUsed / heapMax : 0;

        final Fullness fullness;
        if (heap >= thresholds.getHardHeap() || mspt >= thresholds.getHardMspt()) {
            fullness = Fullness.HARD_FULL;
        } else if (heap >= thresholds.getSoftHeap() || mspt >= thresholds.getSoftMspt()) {
            fullness = Fullness.SOFT_FULL;
        } else {
            fullness = Fullness.OPEN;
        }

        final Report previous = reports.put(server, new Report(fullness, clock.getAsLong()));
        final Fullness was = previous == null ? Fullness.OPEN : previous.getFullness();
        if (was != fullness) {
            log.info(String.format("%s is now %s, heap %.0f%% after GC, %.1f ms per tick", server, fullness,
                    heap * 100, mspt));
        }
    }

    @Override
    public void close() {
        if (dispatcher != null && connection.getStatus() != Connection.Status.CLOSED) {
            connection.closeDispatcher(dispatcher);
        }
    }

    private void onMessage(Message message) {
        try {
            final NetworkEnvelope report = codec.decode(message.getData());
            if (report.getOrigin() != null) {
                record(report.getOrigin(), report.getPayload());
            }
        } catch (Exception exception) {
            log.log(Level.WARNING, "Could not read a load report on " + message.getSubject(), exception);
        }
    }

    /**
     * Where a server turns soft and hard full. Heap is the share of the most the heap may grow to that is still in use
     * after GC, and tick time is the average milliseconds per tick. A report older than {@code reportTtl} counts for
     * nothing.
     */
    @Value
    public static class Thresholds {
        double softHeap;
        double hardHeap;
        double softMspt;
        double hardMspt;
        Duration reportTtl;
    }

    @Value
    private static class Report {
        Fullness fullness;
        long received;
    }
}
