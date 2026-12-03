package me.mykindos.betterpvp.ledger.service;

import io.nats.client.Connection;
import io.nats.client.Nats;
import me.mykindos.betterpvp.ledger.LedgerProtocol;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.ledger.NatsLedgerTransport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The service as its container starts it: configured from its environment, migrating its database, answering on NATS,
 * and silent once closed.
 */
class LedgerServiceApplicationTest {

    private PostgreSQLContainer postgres;
    private GenericContainer<?> nats;

    @AfterEach
    void tearDown() {
        if (nats != null) {
            nats.stop();
        }
        if (postgres != null) {
            postgres.stop();
        }
    }

    @Test
    void aSettingFallsBackWhenUnsetOrBlank() {
        final Map<String, String> settings = Map.of("SET", "15", "BLANK", "  ");

        assertEquals("15", LedgerServiceApplication.setting(settings::get, "SET", "8"));
        assertEquals("8", LedgerServiceApplication.setting(settings::get, "BLANK", "8"));
        assertEquals("8", LedgerServiceApplication.setting(settings::get, "MISSING", "8"));
    }

    @Test
    void itStartsFromItsSettingsAnswersAndGoesQuietWhenClosed() throws Exception {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker is not running");
        postgres = new PostgreSQLContainer("postgres:16-alpine");
        postgres.start();
        nats = new GenericContainer<>("nats:2.10-alpine").withExposedPorts(4222);
        nats.start();
        final String url = "nats://" + nats.getHost() + ":" + nats.getMappedPort(4222);
        final Map<String, String> settings = new HashMap<>();
        settings.put("LEDGER_DB_URL", postgres.getJdbcUrl());
        settings.put("LEDGER_DB_USER", postgres.getUsername());
        settings.put("LEDGER_DB_PASSWORD", postgres.getPassword());
        settings.put("LEDGER_NATS_URL", url);
        settings.put("LEDGER_NATS_PREFIX", "boot");
        settings.put("LEDGER_THREADS", "2");
        settings.put("METRICS_PORT", "0");

        try (Connection client = Nats.connect(url)) {
            final NatsLedgerTransport transport = new NatsLedgerTransport(client, "boot", "server-a",
                    Duration.ofSeconds(5));
            final LedgerServiceApplication.Running running = LedgerServiceApplication.start(settings::get);
            try {
                assertNotEquals(LedgerStatus.UNAVAILABLE, firstAnswer(transport));
            } finally {
                running.close();
            }

            assertEquals(LedgerStatus.UNAVAILABLE, transport.ask(LedgerProtocol.OPEN,
                    LedgerProtocol.encodeOpen("player:boot", 100)).join().getStatus());
        }
    }

    // The endpoint subscribes as it starts, so the first request may arrive before anything is listening
    private static LedgerStatus firstAnswer(NatsLedgerTransport transport) throws InterruptedException {
        final long deadline = System.currentTimeMillis() + 10_000;
        LedgerStatus status = LedgerStatus.UNAVAILABLE;
        while (status == LedgerStatus.UNAVAILABLE && System.currentTimeMillis() < deadline) {
            status = transport.ask(LedgerProtocol.OPEN, LedgerProtocol.encodeOpen("player:boot", 100)).join()
                    .getStatus();
            if (status == LedgerStatus.UNAVAILABLE) {
                Thread.sleep(100);
            }
        }
        return status;
    }
}
