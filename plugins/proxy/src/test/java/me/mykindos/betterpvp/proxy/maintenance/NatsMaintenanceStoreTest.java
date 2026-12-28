package me.mykindos.betterpvp.proxy.maintenance;

import io.nats.client.Connection;
import io.nats.client.Nats;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.helpers.NOPLogger;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@DisplayName("Maintenance shared by two proxies")
class NatsMaintenanceStoreTest {

    private static final AtomicInteger NETWORKS = new AtomicInteger();

    private static GenericContainer<?> nats;
    private static String url;

    private final List<AutoCloseable> opened = new ArrayList<>();
    private final String prefix = "maintenance" + NETWORKS.incrementAndGet();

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

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable closeable : opened.reversed()) {
            closeable.close();
        }
    }

    private NatsMaintenanceStore open(MaintenanceState state) throws Exception {
        final Connection connection = Nats.connect(url);
        opened.add(connection::close);
        final NatsMaintenanceStore store = NatsMaintenanceStore.open(connection, prefix, 1, state, NOPLogger.NOP_LOGGER);
        opened.add(store);
        return store;
    }

    @Test
    @DisplayName("maintenance turned on at one proxy closes the other, which still admits staff and allowed players")
    void sharedAcrossProxies() throws Exception {
        final MaintenanceState first = new MaintenanceState();
        final MaintenanceState second = new MaintenanceState();
        final AtomicInteger closed = new AtomicInteger();
        second.onClosed(closed::incrementAndGet);
        final NatsMaintenanceStore store = open(first);
        open(second);

        store.add(MaintenanceList.STAFF, "Mod_One");
        store.add(MaintenanceList.ALLOW, "Tester");
        store.setEnabled(true);

        eventually(second::isEnabled);
        eventually(() -> second.contains(MaintenanceList.ALLOW, "tester"));
        // The state changes just before its listeners hear of it
        eventually(() -> closed.get() > 0);
        assertEquals(1, closed.get());
        assertTrue(second.admits("mod_one"), "names are compared without case");
        assertTrue(second.admits("TESTER"));
        assertFalse(second.admits("Someone"));

        store.remove(MaintenanceList.ALLOW, "tester");
        eventually(() -> !second.admits("Tester"));

        store.setEnabled(false);
        eventually(() -> !second.isEnabled());
        assertTrue(second.admits("Someone"));
    }

    @Test
    @DisplayName("a proxy that starts during maintenance is closed before it opens")
    void loadsBeforeReturning() throws Exception {
        final NatsMaintenanceStore store = open(new MaintenanceState());
        store.add(MaintenanceList.ALLOW, "Tester");
        store.setEnabled(true);

        final MaintenanceState late = new MaintenanceState();
        open(late);
        assertTrue(late.isEnabled());
        assertTrue(late.admits("Tester"));
    }

    private static void eventually(BooleanSupplier condition) throws InterruptedException {
        for (int attempt = 0; attempt < 100; attempt++) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(50);
        }
        fail("condition never held");
    }
}
