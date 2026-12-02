package me.mykindos.betterpvp.core.network;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Velocity connects a moving player to the next server before they quit the last one. */
@DisplayName("A player switching servers")
class ServerSwitchTest {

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
    @DisplayName("is let into the next server at once, with what they had, before they quit the last one")
    void nextServerClaimsBeforeTheQuit() throws Exception {
        final FakeServer hub = network.server("switch-hub");
        final FakeServer camp = network.server("switch-camp");
        final UUID id = UUID.randomUUID();
        final PlayerMock onHub = hub.arrive(id);
        onHub.setLevel(7);

        final long started = System.nanoTime();
        final PlayerMock onCamp = camp.arrive(id);
        final Duration took = Duration.ofNanos(System.nanoTime() - started);

        assertTrue(took.compareTo(Network.LEASE.dividedBy(2)) < 0, "the claim waited " + took + " for the lease to run out");
        assertEquals(7, onCamp.getLevel(), "the hub did not save them on the way out");
        hub.quit(onHub);
        assertEquals(Set.of(id), camp.getHandoff().owned(), "the quit on the hub took them back");
        assertEquals(Set.of(), hub.getHandoff().owned());
        camp.quit(onCamp);
    }

    @Test
    @DisplayName("is taken back by the last server when the move fails")
    void failedMoveIsReclaimed() throws Exception {
        final FakeServer hub = network.server("failed-hub");
        final FakeServer camp = network.server("failed-camp");
        final UUID id = UUID.randomUUID();
        final PlayerMock onHub = hub.arrive(id);

        assertTrue(camp.getHandoff().arrive(id, Duration.ofSeconds(5)).join());
        // The player never reaches the camp, which lets the claim go
        camp.getHandoff().releaseAbandoned(Set.of(), Duration.ZERO);

        assertTrue(hub.getHandoff().reclaim(onHub, Duration.ofSeconds(5)).join());
        assertEquals(Set.of(id), hub.getHandoff().owned());
        onHub.setLevel(3);
        assertTrue(hub.getHandoff().save(onHub).join(), "the hub's saves are refused after taking them back");
        hub.quit(onHub);
    }

    @Test
    @DisplayName("keeps the new connection's ownership when reconnecting to the same server")
    void reconnectToTheSameServer() throws Exception {
        final FakeServer hub = network.server("reconnect-hub");
        final UUID id = UUID.randomUUID();
        final PlayerMock stale = hub.arrive(id);
        stale.setLevel(4);

        final PlayerMock fresh = hub.arrive(id);
        hub.quit(stale);

        assertEquals(4, fresh.getLevel());
        assertEquals(Set.of(id), hub.getHandoff().owned(), "the old connection's quit gave the new one up");
        hub.quit(fresh);
    }
}
