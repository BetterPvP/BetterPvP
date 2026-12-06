package me.mykindos.betterpvp.clans.clans.repository;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.clans.writer.WriterFixtures;
import me.mykindos.betterpvp.clans.logging.menu.ClanLogMenu;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The clan log and the clans a player was in are read from clan_events. */
class ClanEventLogTest {

    private PluginHarness<Clans, ClansComponent> harness;
    private ClanWriter writer;
    private ClanEventStore events;
    private ClanHistoryStore history;
    private PlayerMock steve;
    private PlayerMock alex;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        // The writer of a network of one server, which records every change's event itself
        writer = WriterFixtures.localClanWriter(harness.getComponent());
        events = harness.getComponent().clanEventStore();
        history = harness.getComponent().clanHistoryStore();
        steve = harness.join("Steve");
        alex = harness.join("Alex");
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void theLogShowsAClansEventsAndThoseTowardItNewestFirst() {
        final Clan wolves = created(1, "Wolves", steve.getUniqueId());
        final Clan bears = created(2, "Bears", alex.getUniqueId());
        writer.claim(wolves, "world/ 0/ 0", steve.getUniqueId());
        writer.ally(bears, wolves, alex.getUniqueId());

        final List<ClanEventRecord> log = events.recent(1, 10).join();
        assertEquals(List.of("ALLIANCE_ACCEPT", "CLAIM", "CREATE"), log.stream().map(ClanEventRecord::getType).toList());
        final ClanEventRecord allied = log.getFirst();
        assertEquals("Alex", allied.getActorName());
        assertEquals("Bears", allied.getClanName());
        assertEquals("Wolves", allied.getTargetClanName());
        final ClanEventRecord claimed = log.get(1);
        assertEquals("Steve", claimed.getActorName());
        assertEquals("world/ 0/ 0", claimed.getChunk());
        assertTrue(claimed.getOccurred() <= System.currentTimeMillis());

        assertEquals(List.of("ALLIANCE_ACCEPT", "CLAIM"), events.recent(1, 2).join().stream()
                .map(ClanEventRecord::getType).toList());
    }

    @Test
    void theLogMenuPagesThroughTheEvents() {
        final Clan wolves = created(1, "Wolves", steve.getUniqueId());
        for (int chunk = 0; chunk < 30; chunk++) {
            writer.claim(wolves, "world/ 0/ " + chunk, steve.getUniqueId());
        }

        final ClanLogMenu menu = new ClanLogMenu("Wolves", 1, events, harness.getPlugin(), null);
        harness.tick();

        // The founding and 30 claims fill two pages of 21
        assertEquals(2, menu.getPageAmount());
    }

    @Test
    void theClansAPlayerFoundedOrJoinedComeFromTheirEvents() {
        final Clan wolves = created(1, "Wolves", steve.getUniqueId());
        final Clan bears = created(2, "Bears", alex.getUniqueId());
        final ClanMember recruit = new ClanMember(steve.getUniqueId(), ClanMember.MemberRank.RECRUIT, "Steve");
        bears.getMembers().add(recruit);
        writer.addMember(bears, recruit);
        writer.removeMember(bears, recruit, steve.getUniqueId());
        writer.disband(bears, alex.getUniqueId());
        wolves.setName("Dire Wolves");
        writer.rename(wolves, steve.getUniqueId());

        // A clan is named as it is now, or as it was when it was disbanded
        final Map<Long, String> steves = history.getClansByPlayer(steve.getUniqueId());
        assertEquals(Map.of(1L, "Dire Wolves", 2L, "Bears"), steves);
        assertEquals(List.of(1L, 2L), List.copyOf(steves.keySet()));
        assertEquals(Map.of(2L, "Bears"), history.getClansByPlayer(alex.getUniqueId()));
    }

    private Clan created(long id, String name, @Nullable UUID leader) {
        final Clan clan = new Clan(id);
        clan.setName(name);
        if (leader != null) {
            clan.getMembers().add(new ClanMember(leader, ClanMember.MemberRank.LEADER, name + " leader"));
        }
        assertTrue(writer.create(clan).join());
        return clan;
    }
}
