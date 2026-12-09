package me.mykindos.betterpvp.clans.network;

import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.events.ClanPropertyUpdateEvent;
import me.mykindos.betterpvp.clans.clans.listeners.ClanPropertyListener;
import me.mykindos.betterpvp.clans.clans.listeners.ListenerFixtures;
import me.mykindos.betterpvp.clans.protocol.ClanMutation;
import me.mykindos.betterpvp.clans.protocol.ClanOp;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.network.Network;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

@DisplayName("Clan energy, experience and points changed on two servers at once")
@Timeout(value = 5, unit = TimeUnit.MINUTES)
class ClanCountersTest {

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
    @DisplayName("both count, whatever each server's copy said before")
    void bothChangesCount() throws Exception {
        final ClanServer first = new ClanServer(network, "counters-1");
        final ClanServer second = new ClanServer(network, "counters-2");
        final long id = 6000;
        assertTrue(first.server.mutate(ClanMutation.builder().op(ClanOp.CREATE).clan(id).name("Savers").realm(1)
                .member(UUID.randomUUID()).build()).isApplied());
        assertTrue(first.server.mutate(ClanMutation.builder().op(ClanOp.PROPERTIES).clan(id)
                .properties(Map.of("ENERGY", "1000", "EXPERIENCE", "10.0", "POINTS", "20")).build()).isApplied());

        // Both servers read 1000 energy, 10 experience and 20 points before their own change
        CompletableFuture.allOf(
                CompletableFuture.runAsync(() -> change(first, id, 500, 2.5, 3)),
                CompletableFuture.runAsync(() -> change(second, id, 300, 1.5, 4))).join();

        Network.await("both changes to be stored", () -> "1800".equals(stored(id, "ENERGY")));
        Network.await("both experience gains to be stored", () -> Double.parseDouble(stored(id, "EXPERIENCE")) == 14.0);
        assertEquals("27", stored(id, "POINTS"));
    }

    @Test
    @DisplayName("drain a clan's energy once a period, however many servers ask")
    void energyDrainsOnceAPeriod() throws Exception {
        final ClanServer first = new ClanServer(network, "drain-1");
        final ClanServer second = new ClanServer(network, "drain-2");
        final long id = 6001;
        assertTrue(first.server.mutate(ClanMutation.builder().op(ClanOp.CREATE).clan(id).name("Sleepers").realm(1)
                .member(UUID.randomUUID()).build()).isApplied());
        assertTrue(first.server.mutate(ClanMutation.builder().op(ClanOp.PROPERTIES).clan(id)
                .properties(Map.of("ENERGY", "1000")).build()).isApplied());

        final CompletableFuture<Map<Long, Integer>> fromFirst = first.writer.drainEnergy(List.of(first.hold(id, 0)), 77);
        final CompletableFuture<Map<Long, Integer>> fromSecond = second.writer.drainEnergy(List.of(second.hold(id, 0)),
                77);
        final List<Map<Long, Integer>> answers = List.of(fromFirst.get(), fromSecond.get());

        // A clan with no territory drains 25 / 12 a period, and only one server hears what was left
        assertEquals(1, answers.stream().filter(answer -> !answer.isEmpty()).count());
        assertEquals(Map.of(id, 998), answers.stream().filter(answer -> !answer.isEmpty()).findFirst().orElseThrow());
        assertEquals("998", stored(id, "ENERGY"));

        assertEquals(Map.of(id, 996), first.writer.drainEnergy(List.of(first.hold(id, 0)), 78).get());
    }

    private static void change(ClanServer server, long id, int energy, double experience, int points) {
        final Clan clan = server.hold(id, 0);
        final ClanPropertyListener listener = ListenerFixtures.clanPropertyListener(server.clanManager, mock(ClientManager.class),
                server.writer);
        listener.onSettingsUpdated(new ClanPropertyUpdateEvent(clan, "ENERGY", 1000 + energy, 1000));
        listener.onSettingsUpdated(new ClanPropertyUpdateEvent(clan, "EXPERIENCE", 10.0 + experience, 10.0));
        listener.onSettingsUpdated(new ClanPropertyUpdateEvent(clan, "POINTS", 20 + points, 20));
        server.writer.flushProperties(true);
    }

    private static String stored(long clan, String property) {
        try (var connection = network.getDataSource().getConnection(); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT value FROM clan_properties WHERE clan = " + clan
                     + " AND property = '" + property + "'")) {
            return result.next() ? result.getString(1) : null;
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
