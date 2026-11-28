package me.mykindos.betterpvp.core.network;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Staff going to a server")
class StaffServerTest {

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

    @Test
    @DisplayName("have Placement allocate a running server, and are refused one that is not running")
    void placementAllocatesTheTarget() throws Exception {
        network.offer("camp", "camp-a");
        final FakeServer hub = network.server("hub-a");

        assertTrue(hub.getHosts().allocate("camp-a").join());
        assertFalse(hub.getHosts().allocate("camp-gone").join());
    }
}
