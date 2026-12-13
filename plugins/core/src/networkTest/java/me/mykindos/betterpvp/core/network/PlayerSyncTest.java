package me.mykindos.betterpvp.core.network;

import me.mykindos.betterpvp.core.client.network.PlayerChange;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushes;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushesFixture;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("A player's record changed on one server")
class PlayerSyncTest {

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
    @DisplayName("is announced to every other server, and not back to the one that changed it")
    void changeReachesOtherServers() throws Exception {
        final FakeServer staff = network.server("sync-staff");
        final FakeServer camp = network.server("sync-camp");
        final FakeServer spawn = network.server("sync-spawn");
        final List<String> heardByStaff = new CopyOnWriteArrayList<>();
        final List<String> heardByCamp = new CopyOnWriteArrayList<>();
        final List<String> heardBySpawn = new CopyOnWriteArrayList<>();
        staff.getChanges().listen((player, change) -> heardByStaff.add(player + " " + change));
        camp.getChanges().listen((player, change) -> heardByCamp.add(player + " " + change));
        spawn.getChanges().listen((player, change) -> heardBySpawn.add(player + " " + change));
        for (FakeServer server : List.of(staff, camp, spawn)) {
            server.getConnection().flush(Duration.ofSeconds(2));
        }

        final UUID player = UUID.randomUUID();
        staff.getChanges().announce(player, PlayerChange.RANK);
        staff.getChanges().announce(player, PlayerChange.PUNISHMENTS);

        Network.await("both servers to hear both changes", () -> heardByCamp.size() == 2 && heardBySpawn.size() == 2);
        assertEquals(List.of(player + " RANK", player + " PUNISHMENTS"), heardByCamp);
        assertEquals(heardByCamp, heardBySpawn);
        Thread.sleep(300);
        assertTrue(heardByStaff.isEmpty(), "the server that made the change was told about it");
    }

    @Test
    @DisplayName("is written before the next server may take the player")
    void handoffWaitsForQueuedWrites() throws Exception {
        final FakeServer from = network.server("sync-from");
        final FakeServer to = network.server("sync-to");
        final UUID id = UUID.randomUUID();
        final PlayerMock player = from.arrive(id);
        final CompletableFuture<Void> written = new CompletableFuture<>();
        from.setFlush(leaving -> written);

        final CompletableFuture<Void> leaving = from.getHandoff().leave(player);
        final CompletableFuture<Boolean> claimed = to.getHandoff().arrive(id, Duration.ofSeconds(20));
        Thread.sleep(1000);
        assertFalse(leaving.isDone(), "the player was released before their changes were written");
        assertFalse(claimed.isDone(), "the next server took the player before their changes were written");

        written.complete(null);
        leaving.get(5, TimeUnit.SECONDS);
        assertTrue(claimed.get(5, TimeUnit.SECONDS));
        player.disconnect();
    }

    @Test
    @DisplayName("waits for every feature's queued writes, not just the first to finish")
    void handoffWaitsForEveryFeature() throws Exception {
        final FakeServer from = network.server("sync-features-from");
        final FakeServer to = network.server("sync-features-to");
        final UUID id = UUID.randomUUID();
        final PlayerMock player = from.arrive(id);
        final CompletableFuture<Void> professions = new CompletableFuture<>();
        final PlayerDataFlushes flushes = PlayerDataFlushesFixture.create();
        flushes.register(leaving -> CompletableFuture.completedFuture(null));
        flushes.register(leaving -> professions);
        from.setFlush(flushes);

        final CompletableFuture<Void> leaving = from.getHandoff().leave(player);
        final CompletableFuture<Boolean> claimed = to.getHandoff().arrive(id, Duration.ofSeconds(20));
        Thread.sleep(1000);
        assertFalse(claimed.isDone(), "the next server took the player before their profession progress was written");

        professions.complete(null);
        leaving.get(5, TimeUnit.SECONDS);
        assertTrue(claimed.get(5, TimeUnit.SECONDS));
        player.disconnect();
    }
}
