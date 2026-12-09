package me.mykindos.betterpvp.sessions.service;

import io.micrometer.core.instrument.Tags;
import io.nats.client.Connection;
import io.nats.client.Nats;
import io.nats.client.Options;
import me.mykindos.betterpvp.metrics.MetricsExporter;
import me.mykindos.betterpvp.metrics.NatsMetrics;
import me.mykindos.betterpvp.network.protocol.Subjects;
import me.mykindos.betterpvp.service.lease.OwnerLease;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.function.Function;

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
        // A deposed instance's book is out of date, so it exits and comes back as a fresh standby
        final Running running = start(System::getenv, () -> System.exit(1));
        final CountDownLatch stopped = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            running.close();
            stopped.countDown();
        }));
        LOG.log(System.Logger.Level.INFO, "Sessions service is answering on NATS");
        stopped.await();
    }

    /**
     * Connects to NATS and starts answering. {@code settings} maps each environment variable named above to its value,
     * or null when it is unset.
     */
    static @NotNull Running start(@NotNull Function<String, String> settings, @NotNull Runnable onDeposed)
            throws Exception {
        final Options.Builder options = new Options.Builder()
                .server(setting(settings, "SESSIONS_NATS_URL", Options.DEFAULT_URL))
                .maxReconnects(-1);
        final String token = setting(settings, "SESSIONS_NATS_TOKEN", "");
        if (!token.isBlank()) {
            options.token(token.toCharArray());
        }
        final Connection nats = Nats.connect(options.build());
        final MetricsExporter metrics = new MetricsExporter(
                Integer.parseInt(setting(settings, "METRICS_PORT", "9464")), Tags.of("service", "sessions-service"));
        new NatsMetrics(nats).bindTo(metrics.getRegistry());

        final LeaseBook book = new LeaseBook(Long.parseLong(setting(settings, "SESSIONS_LEASE_MILLIS", "15000")),
                Long.parseLong(setting(settings, "SESSIONS_PROXY_TIMEOUT_MILLIS", "15000")), System::currentTimeMillis);
        final String prefix = setting(settings, "SESSIONS_NATS_PREFIX", Subjects.DEFAULT_PREFIX);
        final OwnerLease owner = OwnerLease.open(nats, prefix, "sessions",
                setting(settings, "HOSTNAME", UUID.randomUUID().toString()),
                Duration.ofMillis(Long.parseLong(setting(settings, "SESSIONS_OWNER_TTL_MILLIS", "6000"))),
                ownerReplicas(settings));
        final SessionEndpoint endpoint = new SessionEndpoint(nats, prefix, book,
                Executors.newScheduledThreadPool(Integer.parseInt(setting(settings, "SESSIONS_THREADS", "4"))),
                Long.parseLong(setting(settings, "SESSIONS_MAX_WAIT_MILLIS", "30000")), owner, onDeposed);
        endpoint.start();
        return new Running(endpoint, nats, metrics);
    }

    /**
     * How many NATS nodes keep the owner lease. It defaults to the cluster's three, because a bucket on one node stops
     * every request while that node restarts.
     */
    static int ownerReplicas(@NotNull Function<String, String> settings) {
        return Integer.parseInt(setting(settings, "SESSIONS_OWNER_REPLICAS", "3"));
    }

    /**
     * The value of {@code key} in {@code settings}, or {@code fallback} when it is unset or blank.
     */
    static @NotNull String setting(@NotNull Function<String, String> settings, @NotNull String key,
                                   @NotNull String fallback) {
        final String value = settings.apply(key);
        return value == null || value.isBlank() ? fallback : value;
    }

    /**
     * A started service. Closing it stops answering, then drops NATS and the metrics server.
     */
    static final class Running implements AutoCloseable {

        private final SessionEndpoint endpoint;
        private final Connection nats;
        private final MetricsExporter metrics;

        private Running(SessionEndpoint endpoint, Connection nats, MetricsExporter metrics) {
            this.endpoint = endpoint;
            this.nats = nats;
            this.metrics = metrics;
        }

        @Override
        public void close() {
            endpoint.close();
            try {
                nats.close();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            metrics.close();
        }
    }
}
