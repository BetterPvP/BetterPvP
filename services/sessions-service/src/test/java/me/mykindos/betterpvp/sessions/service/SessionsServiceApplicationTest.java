package me.mykindos.betterpvp.sessions.service;

import io.nats.client.Connection;
import io.nats.client.Nats;
import me.mykindos.betterpvp.sessions.SessionCalls;
import me.mykindos.betterpvp.sessions.SessionProtocol;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The service as its container starts it: configured from its environment, answering on NATS, and silent once closed.
 */
class SessionsServiceApplicationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(3);

    private static GenericContainer<?> nats;

    @AfterAll
    static void stopNats() {
        if (nats != null) {
            nats.stop();
        }
    }

    @Test
    void aSettingFallsBackWhenUnsetOrBlank() {
        final Map<String, String> settings = Map.of("SET", "15", "BLANK", "  ");

        assertEquals("15", SessionsServiceApplication.setting(settings::get, "SET", "1"));
        assertEquals("1", SessionsServiceApplication.setting(settings::get, "BLANK", "1"));
        assertEquals("1", SessionsServiceApplication.setting(settings::get, "MISSING", "1"));
    }

    @Test
    void theOwnerLeaseIsKeptOnEveryNatsNodeUnlessSetOtherwise() {
        assertEquals(3, SessionsServiceApplication.ownerReplicas(key -> null));
        assertEquals(1, SessionsServiceApplication.ownerReplicas(Map.of("SESSIONS_OWNER_REPLICAS", "1")::get));
    }

    @Test
    void itStartsFromItsSettingsAnswersAndGoesQuietWhenClosed() throws Exception {
        final String url = startNats();
        final Map<String, String> settings = new HashMap<>();
        settings.put("SESSIONS_NATS_URL", url);
        settings.put("SESSIONS_NATS_TOKEN", "unused-by-this-server");
        settings.put("SESSIONS_NATS_PREFIX", "boot");
        settings.put("SESSIONS_THREADS", "2");
        settings.put("HOSTNAME", "boot-test");
        settings.put("METRICS_PORT", "0");
        // One NATS node here, where the cluster's default of three replicas cannot be placed
        settings.put("SESSIONS_OWNER_REPLICAS", "1");

        try (Connection client = Nats.connect(url)) {
            final SessionCalls calls = new SessionCalls(client, "boot", "proxy-1");
            final SessionsServiceApplication.Running running = SessionsServiceApplication.start(settings::get, () -> { });
            try {
                assertTrue(answers(calls), "the started service never answered");
            } finally {
                running.close();
            }

            assertThrows(CompletionException.class,
                    () -> calls.ask(SessionProtocol.ONLINE, Map.of(), Duration.ofMillis(500)).join());
        }
    }

    private static boolean answers(SessionCalls calls) throws InterruptedException {
        final long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline) {
            try {
                calls.ask(SessionProtocol.ONLINE, Map.of(), TIMEOUT).join();
                return true;
            } catch (CompletionException notYet) {
                Thread.sleep(100);
            }
        }
        return false;
    }

    private static String startNats() {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker is not running");
        nats = new GenericContainer<>(DockerImageName.parse("nats:2.11-alpine"))
                .withCommand("-js")
                .withExposedPorts(4222)
                .waitingFor(Wait.forLogMessage(".*Server is ready.*", 1));
        nats.start();
        return "nats://" + nats.getHost() + ":" + nats.getMappedPort(4222);
    }
}
