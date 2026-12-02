package me.mykindos.betterpvp.sessions.service;

import me.mykindos.betterpvp.service.lease.OwnerLease;
import io.nats.client.Connection;
import io.nats.client.Nats;
import io.nats.client.Options;
import me.mykindos.betterpvp.metrics.MetricsExporter;
import me.mykindos.betterpvp.metrics.NatsMetrics;
import me.mykindos.betterpvp.network.protocol.Subjects;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

/**
 * The sessions service. It decides which server owns each player and which proxy each account is on, reached over
 * NATS.
 * <p>
 * Configured from the environment: {@code SESSIONS_NATS_URL}, {@code SESSIONS_NATS_TOKEN}, {@code SESSIONS_NATS_PREFIX},
 * {@code SESSIONS_LEASE_MILLIS}, {@code SESSIONS_PROXY_TIMEOUT_MILLIS}, {@code SESSIONS_MAX_WAIT_MILLIS},
 * {@code SESSIONS_THREADS}, {@code SESSIONS_OWNER_TTL_MILLIS} and {@code SESSIONS_OWNER_REPLICAS}. Metrics are served
 * on {@code METRICS_PORT}.
 */
public final class SessionsServiceApplication {

    private static final System.Logger LOG = System.getLogger(SessionsServiceApplication.class.getName());

    private SessionsServiceApplication() {
    }

    public static void main(String[] args) throws Exception {
        final Options.Builder options = new Options.Builder()
                .server(env("SESSIONS_NATS_URL", Options.DEFAULT_URL))
                .maxReconnects(-1);
        final String token = env("SESSIONS_NATS_TOKEN", "");
        if (!token.isBlank()) {
            options.token(token.toCharArray());
        }
        final Connection nats = Nats.connect(options.build());
        final MetricsExporter metrics = MetricsExporter.forService("sessions-service");
        new NatsMetrics(nats).bindTo(metrics.getRegistry());

        final LeaseBook book = new LeaseBook(Long.parseLong(env("SESSIONS_LEASE_MILLIS", "15000")),
                Long.parseLong(env("SESSIONS_PROXY_TIMEOUT_MILLIS", "15000")), System::currentTimeMillis);
        final String prefix = env("SESSIONS_NATS_PREFIX", Subjects.DEFAULT_PREFIX);
        final OwnerLease owner = OwnerLease.open(nats, prefix, "sessions", env("HOSTNAME", UUID.randomUUID().toString()),
                Duration.ofMillis(Long.parseLong(env("SESSIONS_OWNER_TTL_MILLIS", "6000"))),
                Integer.parseInt(env("SESSIONS_OWNER_REPLICAS", "1")));
        // A deposed instance's book is out of date, so it exits and comes back as a fresh standby
        final SessionEndpoint endpoint = new SessionEndpoint(nats, prefix, book,
                Executors.newScheduledThreadPool(Integer.parseInt(env("SESSIONS_THREADS", "4"))),
                Long.parseLong(env("SESSIONS_MAX_WAIT_MILLIS", "30000")), owner, () -> System.exit(1));
        endpoint.start();

        final CountDownLatch stopped = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            endpoint.close();
            try {
                nats.close();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            metrics.close();
            stopped.countDown();
        }));
        LOG.log(System.Logger.Level.INFO, "Sessions service is answering on NATS");
        stopped.await();
    }

    private static @NotNull String env(@NotNull String key, @NotNull String fallback) {
        final String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }
}
