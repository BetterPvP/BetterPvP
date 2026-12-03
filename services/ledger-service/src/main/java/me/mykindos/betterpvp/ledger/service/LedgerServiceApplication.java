package me.mykindos.betterpvp.ledger.service;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.micrometer.core.instrument.Tags;
import io.nats.client.Connection;
import io.nats.client.Nats;
import io.nats.client.Options;
import me.mykindos.betterpvp.metrics.MetricsExporter;
import me.mykindos.betterpvp.metrics.NatsMetrics;
import me.mykindos.betterpvp.network.protocol.Subjects;
import org.flywaydb.core.Flyway;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.function.Function;

/**
 * The ledger service: the only writer of balances, reached over NATS.
 * <p>
 * Configured from the environment: {@code LEDGER_NATS_URL}, {@code LEDGER_DB_URL}, {@code LEDGER_DB_USER},
 * {@code LEDGER_DB_PASSWORD}, {@code LEDGER_THREADS} and {@code LEDGER_NATS_PREFIX}, which matches the servers'
 * {@code core.nats.prefix}. Metrics are served on {@code METRICS_PORT}.
 */
public final class LedgerServiceApplication {

    private static final System.Logger LOG = System.getLogger(LedgerServiceApplication.class.getName());

    private LedgerServiceApplication() {
    }

    public static void main(String[] args) throws Exception {
        final Running running = start(System::getenv);
        final CountDownLatch stopped = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            running.close();
            stopped.countDown();
        }));
        LOG.log(System.Logger.Level.INFO, "Ledger service is answering on NATS");
        stopped.await();
    }

    /**
     * Migrates the database, connects to NATS and starts answering. {@code settings} maps each environment variable
     * named above to its value, or null when it is unset.
     */
    static @NotNull Running start(@NotNull Function<String, String> settings) throws Exception {
        final int threads = Integer.parseInt(setting(settings, "LEDGER_THREADS", "8"));
        final HikariDataSource dataSource = dataSource(
                setting(settings, "LEDGER_DB_URL", "jdbc:postgresql://localhost:5432/ledger"),
                setting(settings, "LEDGER_DB_USER", "ledger"), setting(settings, "LEDGER_DB_PASSWORD", ""), threads);
        migrate(dataSource);

        final Connection nats = Nats.connect(new Options.Builder()
                .server(setting(settings, "LEDGER_NATS_URL", Options.DEFAULT_URL))
                .maxReconnects(-1)
                .build());
        final MetricsExporter metrics = new MetricsExporter(
                Integer.parseInt(setting(settings, "METRICS_PORT", "9464")), Tags.of("service", "ledger-service"));
        new NatsMetrics(nats).bindTo(metrics.getRegistry());
        final NatsLedgerEndpoint endpoint = new NatsLedgerEndpoint(nats,
                setting(settings, "LEDGER_NATS_PREFIX", Subjects.DEFAULT_PREFIX),
                new LedgerRequests(new PostgresLedgerStore(dataSource)), Executors.newFixedThreadPool(threads));
        endpoint.start();
        return new Running(endpoint, nats, dataSource, metrics);
    }

    public static @NotNull HikariDataSource dataSource(@NotNull String url, @NotNull String user,
                                                       @NotNull String password, int poolSize) {
        final HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(user);
        config.setPassword(password);
        config.setMaximumPoolSize(poolSize);
        return new HikariDataSource(config);
    }

    public static void migrate(@NotNull HikariDataSource dataSource) {
        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/ledger")
                .load()
                .migrate();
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
     * A started service. Closing it stops answering, then drops NATS, the database pool and the metrics server.
     */
    static final class Running implements AutoCloseable {

        private final NatsLedgerEndpoint endpoint;
        private final Connection nats;
        private final HikariDataSource dataSource;
        private final MetricsExporter metrics;

        private Running(NatsLedgerEndpoint endpoint, Connection nats, HikariDataSource dataSource,
                        MetricsExporter metrics) {
            this.endpoint = endpoint;
            this.nats = nats;
            this.dataSource = dataSource;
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
            dataSource.close();
            metrics.close();
        }
    }
}
