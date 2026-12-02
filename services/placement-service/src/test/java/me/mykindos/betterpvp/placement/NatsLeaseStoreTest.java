package me.mykindos.betterpvp.placement;

import io.nats.client.Connection;
import io.nats.client.Nats;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** A lease is written only against the revision it was read at, so of two writers racing, one wins. */
@DisplayName("Leases in JetStream")
class NatsLeaseStoreTest {

    private static final AtomicInteger NETWORKS = new AtomicInteger();
    private static GenericContainer<?> nats;
    private static String url;

    private Connection connection;
    private NatsLeaseStore leases;

    @BeforeAll
    static void startNats() {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker is not running");
        nats = new GenericContainer<>(DockerImageName.parse("nats:2.11-alpine"))
                .withCommand("-js")
                .withExposedPorts(4222)
                .waitingFor(Wait.forLogMessage(".*Server is ready.*", 1));
        nats.start();
        url = "nats://" + nats.getHost() + ":" + nats.getMappedPort(4222);
    }

    @AfterAll
    static void stopNats() {
        if (nats != null) {
            nats.stop();
        }
    }

    @BeforeEach
    void setUp() throws Exception {
        connection = Nats.connect(url);
        leases = NatsLeaseStore.open(connection, "leases" + NETWORKS.incrementAndGet(), 1);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        connection.close();
    }

    @Test
    @DisplayName("a new lease reads back with its server and time")
    void readsBack() throws Exception {
        assertTrue(leases.claim("camp", 1, "camp-a", 1234, null));

        final Lease lease = leases.read("camp", 1).orElseThrow();
        assertEquals("camp-a", lease.getServer());
        assertEquals(1234, lease.getPlaced());
    }

    @Test
    @DisplayName("of two writers creating the same lease, only the first lands")
    void secondCreateLoses() throws Exception {
        assertTrue(leases.claim("camp", 1, "camp-a", 1, null));

        assertFalse(leases.claim("camp", 1, "camp-b", 2, null));
        assertEquals("camp-a", leases.read("camp", 1).orElseThrow().getServer());
    }

    @Test
    @DisplayName("replacing a lease that changed since it was read loses")
    void staleReplaceLoses() throws Exception {
        leases.claim("camp", 1, "camp-a", 1, null);
        final Lease read = leases.read("camp", 1).orElseThrow();
        assertTrue(leases.claim("camp", 1, "camp-b", 2, read));

        assertFalse(leases.claim("camp", 1, "camp-c", 3, read));
        assertEquals("camp-b", leases.read("camp", 1).orElseThrow().getServer());
    }

    @Test
    @DisplayName("releasing a lease that changed since it was read loses")
    void staleReleaseLoses() throws Exception {
        leases.claim("camp", 1, "camp-a", 1, null);
        final Lease read = leases.read("camp", 1).orElseThrow();
        leases.claim("camp", 1, "camp-b", 2, read);

        assertFalse(leases.release("camp", 1, read));
        assertTrue(leases.read("camp", 1).isPresent());

        assertTrue(leases.release("camp", 1, leases.read("camp", 1).orElseThrow()));
        assertTrue(leases.read("camp", 1).isEmpty());
    }

    @Test
    @DisplayName("before any server advertises, no lease is advertised")
    void nothingAdvertisedYet() throws Exception {
        assertFalse(leases.isAdvertised("camp", 1, "camp-a"));
    }

    @Test
    @DisplayName("opening the store twice shares one bucket")
    void reopens() throws Exception {
        leases.claim("camp", 1, "camp-a", 1, null);

        final NatsLeaseStore again = NatsLeaseStore.open(connection, "leases" + NETWORKS.get(), 1);

        assertEquals("camp-a", again.read("camp", 1).orElseThrow().getServer());
    }

}
