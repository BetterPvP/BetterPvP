package me.mykindos.betterpvp.core.network;

import me.mykindos.betterpvp.core.framework.net.LabelLeases;
import me.mykindos.betterpvp.core.framework.net.NatsLabelLeases;
import me.mykindos.betterpvp.network.protocol.DirectoryKeys;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Server labels")
class ServerLabelTest {

    private static Network network;

    @BeforeAll
    static void start() throws Exception {
        MockBukkit.mock();
        network = new Network();
    }

    @AfterAll
    static void stop() throws Exception {
        if (network != null) {
            network.close();
        }
        MockBukkit.unmock();
    }

    private LabelLeases leases(String prefix, String name) throws Exception {
        return NatsLabelLeases.open(network.connect(name), DirectoryKeys.labels(prefix), 1, Network.LEASE);
    }

    @Test
    @DisplayName("go to the lowest free number of each role")
    void lowestFreePerRole() throws Exception {
        final String prefix = network.getPrefix() + "a";
        assertEquals("camp-1", leases(prefix, "camp-a").claim("camp", "camp-a"));
        assertEquals("camp-2", leases(prefix, "camp-b").claim("camp", "camp-b"));
        assertEquals("hub-1", leases(prefix, "hub-a").claim("hub", "hub-a"));
    }

    @Test
    @DisplayName("come back to a server that restarts inside its lease")
    void restartKeepsLabel() throws Exception {
        final String prefix = network.getPrefix() + "b";
        assertEquals("camp-1", leases(prefix, "camp-a").claim("camp", "camp-a"));
        assertEquals("camp-2", leases(prefix, "camp-b").claim("camp", "camp-b"));
        assertEquals("camp-1", leases(prefix, "camp-a-again").claim("camp", "camp-a"));
    }

    @Test
    @DisplayName("are free for the next server once released")
    void releasedLabelIsReused() throws Exception {
        final String prefix = network.getPrefix() + "c";
        final LabelLeases first = leases(prefix, "camp-a");
        assertEquals("camp-1", first.claim("camp", "camp-a"));
        assertEquals("camp-2", leases(prefix, "camp-b").claim("camp", "camp-b"));

        first.release("camp-1", "camp-a");
        assertEquals("camp-1", leases(prefix, "camp-c").claim("camp", "camp-c"));
    }

    @Test
    @DisplayName("are only freed by their holder")
    void releaseByAnotherServerKeepsLabel() throws Exception {
        final String prefix = network.getPrefix() + "d";
        final LabelLeases leases = leases(prefix, "camp-a");
        assertEquals("camp-1", leases.claim("camp", "camp-a"));

        leases.release("camp-1", "camp-b");
        assertEquals("camp-2", leases(prefix, "camp-c").claim("camp", "camp-c"));
    }

    @Test
    @DisplayName("lapse after a crash, and the crashed server cannot renew one taken since")
    void crashedLabelLapses() throws Exception {
        final String prefix = network.getPrefix() + "e";
        final LabelLeases crashed = leases(prefix, "camp-a");
        assertEquals("camp-1", crashed.claim("camp", "camp-a"));

        Thread.sleep(Network.LEASE.toMillis() * 2);
        assertEquals("camp-1", leases(prefix, "camp-b").claim("camp", "camp-b"));
        assertFalse(crashed.renew("camp-1", "camp", "camp-a"));
    }

    @Test
    @DisplayName("stay held while renewed past their lease")
    void renewalHoldsLabel() throws Exception {
        final String prefix = network.getPrefix() + "f";
        final LabelLeases holder = leases(prefix, "camp-a");
        assertEquals("camp-1", holder.claim("camp", "camp-a"));

        for (int i = 0; i < 6; i++) {
            Thread.sleep(Network.LEASE.toMillis() / 3);
            assertTrue(holder.renew("camp-1", "camp", "camp-a"));
        }
        assertEquals("camp-2", leases(prefix, "camp-b").claim("camp", "camp-b"));
    }

    @Test
    @DisplayName("never repeat when many servers start at once")
    void concurrentClaimsAreUnique() throws Exception {
        final String prefix = network.getPrefix() + "g";
        final int servers = 12;
        final List<LabelLeases> each = new ArrayList<>();
        for (int i = 0; i < servers; i++) {
            each.add(leases(prefix, "camp-" + i));
        }

        final List<CompletableFuture<String>> claims = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(servers)) {
            for (int i = 0; i < servers; i++) {
                final LabelLeases leases = each.get(i);
                final String server = "camp-" + i;
                claims.add(CompletableFuture.supplyAsync(() -> {
                    try {
                        return leases.claim("camp", server);
                    } catch (Exception exception) {
                        throw new IllegalStateException(exception);
                    }
                }, pool));
            }
        }

        final Set<String> labels = new HashSet<>();
        claims.forEach(claim -> labels.add(claim.join()));
        assertEquals(servers, labels.size());
        for (int i = 1; i <= servers; i++) {
            assertTrue(labels.contains("camp-" + i));
        }
    }
}
