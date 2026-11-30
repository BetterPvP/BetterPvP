package me.mykindos.betterpvp.clans.network;

import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.clans.protocol.ClanMutation;
import me.mykindos.betterpvp.clans.protocol.ClanOp;
import me.mykindos.betterpvp.core.network.Network;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("A pillage started on one server")
class PillageEverywhereTest {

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
    @DisplayName("is known on every other server")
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

        // What a kill to 100% dominance does on the server it happened on
        camp.pillages.startPillage(new Pillage(raiders, raided));
        camp.writer.removeEnemy(raiders, raided);

        Network.await("the other server to know of the pillage",
                () -> spawn.pillages.isBeingPillaged(raidedElsewhere));
    }
}
