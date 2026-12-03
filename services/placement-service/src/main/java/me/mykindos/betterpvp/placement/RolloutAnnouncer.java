package me.mykindos.betterpvp.placement;

import io.nats.client.Connection;
import lombok.extern.java.Log;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import me.mykindos.betterpvp.network.protocol.RolloutMessages;
import me.mykindos.betterpvp.network.protocol.Subjects;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * Tells every {@link ServerPool#outdated() outdated} server so over NATS, on a fixed interval, until it is gone. A
 * server hears it as often as it is sent and acts on the first.
 */
@Log
public class RolloutAnnouncer implements AutoCloseable {

    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final ServerPool pool;
    private final Connection connection;
    private final String subject;
    private final String origin;
    private final Set<String> told = ConcurrentHashMap.newKeySet();
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(runnable -> {
        final Thread thread = new Thread(runnable, "rollout-announcer");
        thread.setDaemon(true);
        return thread;
    });

    public RolloutAnnouncer(ServerPool pool, Connection connection, String prefix, String origin) {
        this.pool = pool;
        this.connection = connection;
        this.subject = Subjects.bus(prefix, RolloutMessages.OUTDATED);
        this.origin = origin;
    }

    public void start(Duration every) {
        timer.scheduleWithFixedDelay(this::announce, 0, every.toMillis(), TimeUnit.MILLISECONDS);
    }

    void announce() {
        try {
            final List<String> outdated = pool.outdated();
            told.retainAll(outdated);
            for (String server : outdated) {
                if (told.add(server)) {
                    log.info(server + " runs an older version, telling it to move its players and stop");
                }
                connection.publish(subject, codec.encode(new NetworkEnvelope(RolloutMessages.OUTDATED, origin, null,
                        false, Map.of(RolloutMessages.SERVER, server))));
            }
        } catch (Exception exception) {
            log.log(Level.WARNING, "Could not look for outdated servers", exception);
        }
    }

    @Override
    public void close() {
        timer.shutdownNow();
    }
}
