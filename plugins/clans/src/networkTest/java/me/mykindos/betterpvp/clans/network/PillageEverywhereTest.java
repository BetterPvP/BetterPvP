package me.mykindos.betterpvp.clans.network;

import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.core.components.clans.IClan;
import me.mykindos.betterpvp.clans.protocol.ClanMutation;
import me.mykindos.betterpvp.clans.protocol.ClanOp;
import me.mykindos.betterpvp.core.network.Network;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("A pillage started on one server")
@Timeout(value = 5, unit = TimeUnit.MINUTES)
class PillageEverywhereTest {

    private static Network network;

    @BeforeAll
    static void start() throws Exception {
        MockBukkit.mock();
        network = new Network();
        // Re-reading a clan joins its members to core's clients table, which only the clan tables are made without
        try (var connection = network.getDataSource().getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS clients (uuid VARCHAR(36) PRIMARY KEY, name VARCHAR(16))");
        }
    }

    @AfterAll
    static void stop() throws Exception {
        if (network != null) {
            network.close();
        }
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("is started once, known on every other server, and still running after a restart")
    void isKnownElsewhere() throws Exception {
        final ClanServer camp = new ClanServer(network, "pillage-1");
        final ClanServer spawn = new ClanServer(network, "pillage-2");
        final long pillager = 7000;
        final long pillaged = 7001;
        assertTrue(camp.server.mutate(ClanMutation.builder().op(ClanOp.CREATE).clan(pillager).name("Raiders").realm(1)
                .member(UUID.randomUUID()).build()).isApplied());
        assertTrue(camp.server.mutate(ClanMutation.builder().op(ClanOp.CREATE).clan(pillaged).name("Raided").realm(1)
                .member(UUID.randomUUID()).build()).isApplied());
        assertTrue(camp.server.mutate(ClanMutation.builder().op(ClanOp.ENEMY).clan(pillager).other(pillaged).build())
                .isApplied());
        final Clan raiders = camp.hold(pillager, 0);
        final Clan raided = camp.hold(pillaged, 0);
        final Clan raidedElsewhere = spawn.hold(pillaged, 0);
        spawn.hold(pillager, 0);

        // Kills on both servers reached full dominance at once, and each asks to start the pillage
        final boolean started = camp.writer.pillage(pillage(raiders, raided)).get();
        final boolean startedTwice = spawn.writer.pillage(pillage(spawn.held.get(pillager), raidedElsewhere)).get();

        assertTrue(started);
        assertFalse(startedTwice, "The pillage starts once, on one server");
        Network.await("the other server to know of the pillage",
                () -> spawn.pillages.isBeingPillaged(raidedElsewhere));
        assertTrue(spawn.pillages.isPillaging(spawn.held.get(pillager), raidedElsewhere));

        // A server that starts while the pillage runs picks it up
        final ClanServer restarted = new ClanServer(network, "pillage-3");
        final Clan raidedAfterRestart = restarted.hold(pillaged, 0);
        restarted.hold(pillager, 0);
        restarted.feed.adoptPillages(restarted.pillageStore.getActivePillages());
        assertTrue(restarted.pillages.isBeingPillaged(raidedAfterRestart));
        assertEquals(-1, dominance(pillager, pillaged), "The pillage ended the enmity");
    }

    private static Pillage pillage(IClan pillager, IClan pillaged) {
        final Pillage pillage = new Pillage(pillager, pillaged);
        final long now = System.currentTimeMillis();
        pillage.setPillageStartTime(now);
        pillage.setPillageFinishTime(now + 600_000);
        pillage.setAbsolutionFinishTime(now + 600_000);
        return pillage;
    }

    private static int dominance(long clan, long enemy) {
        try (var connection = network.getDataSource().getConnection(); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT dominance FROM clan_enemies WHERE clan = " + clan
                     + " AND enemy_clan = " + enemy)) {
            return result.next() ? result.getInt(1) : -1;
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
