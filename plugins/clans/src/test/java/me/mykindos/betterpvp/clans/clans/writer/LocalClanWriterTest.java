package me.mykindos.betterpvp.clans.clans.writer;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.clans.clans.pillage.StoredPillage;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventEntry;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventRows;
import me.mykindos.betterpvp.clans.clans.repository.ClanMemberStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanPillageStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRelationStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.clans.repository.ClanTerritoryStore;
import me.mykindos.betterpvp.clans.protocol.ClanEventType;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.components.clans.data.ClanTerritory;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A network of one server writes every clan change straight to its own tables, and both sides of a relation at once,
 * and records each change's clan event as the Clans service would.
 */
class LocalClanWriterTest {

    private PluginHarness<Clans, ClansComponent> harness;
    private ClanRepository repository;
    private ClanMemberStore members;
    private ClanRelationStore relations;
    private ClanTerritoryStore territories;
    private ClanPillageStore pillageStore;
    private LocalClanWriter writer;
    private Clan wolves;
    private Clan bears;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        repository = harness.getComponent().clanRepository();
        members = harness.getComponent().clanMemberStore();
        relations = harness.getComponent().clanRelationStore();
        territories = harness.getComponent().clanTerritoryStore();
        pillageStore = harness.getComponent().clanPillageStore();
        writer = new LocalClanWriter(repository, members, relations, territories, pillageStore,
                harness.getComponent()::campPermissions, harness.getComponent().pillageHandler(), harness.getComponent().clanEventStore());
        wolves = created(1, "Wolves");
        bears = created(2, "Bears");
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void aClanIsCreatedRenamedAndDisbanded() {
        assertEquals(List.of(1L, 2L), repository.getIds().stream().sorted().toList());

        wolves.setName("Dire Wolves");
        writer.rename(wolves, null);
        assertEquals("Dire Wolves", repository.getName(1).orElseThrow());

        writer.disband(wolves, null);
        assertEquals(List.of(2L), repository.getIds());

        final List<ClanEventRows.Row> events = ClanEventRows.of(harness.getDatabase(), 1);
        assertEquals(List.of("CREATE", "RENAME", "DISBAND"), events.stream().map(ClanEventRows.Row::getType).toList());
        assertEquals("Wolves", events.getFirst().getClanName());
        assertEquals("Dire Wolves", events.get(1).getClanName());
    }

    @Test
    void membersJoinChangeRankHandOverAndLeave() {
        final PlayerMock leader = harness.join("Leader");
        final PlayerMock heir = harness.join("Heir");
        final ClanMember first = new ClanMember(leader.getUniqueId(), ClanMember.MemberRank.LEADER, "Leader");
        final ClanMember second = new ClanMember(heir.getUniqueId(), ClanMember.MemberRank.RECRUIT, "Heir");
        writer.addMember(wolves, first);
        writer.addMember(wolves, second);

        second.setRank(ClanMember.MemberRank.MEMBER);
        writer.promote(wolves, second, leader.getUniqueId());
        assertEquals(ClanMember.MemberRank.MEMBER, rankOf(second));

        second.setRank(ClanMember.MemberRank.RECRUIT);
        writer.demote(wolves, second, leader.getUniqueId());
        assertEquals(ClanMember.MemberRank.RECRUIT, rankOf(second));

        first.setRank(ClanMember.MemberRank.ADMIN);
        second.setRank(ClanMember.MemberRank.LEADER);
        writer.transferLeadership(wolves, first, second);
        assertEquals(ClanMember.MemberRank.ADMIN, rankOf(first));
        assertEquals(ClanMember.MemberRank.LEADER, rankOf(second));

        writer.removeMember(wolves, first, leader.getUniqueId());
        assertEquals(1, members.getMembers(1).size());
        writer.removeMember(wolves, second, leader.getUniqueId());

        final List<ClanEventRows.Row> events = ClanEventRows.of(harness.getDatabase(), 1);
        assertEquals(List.of("CREATE", "JOIN", "JOIN", "PROMOTE", "DEMOTE", "LEADER_TRANSFER", "LEAVE", "KICK"),
                events.stream().map(ClanEventRows.Row::getType).toList());
        final ClanEventRows.Row joined = events.get(2);
        assertEquals(heir.getUniqueId(), joined.getActor());
        assertEquals("RECRUIT", joined.getRank());
        final ClanEventRows.Row promoted = events.get(3);
        assertEquals(leader.getUniqueId(), promoted.getActor());
        assertEquals(heir.getUniqueId(), promoted.getTarget());
        assertEquals("MEMBER", promoted.getRank());
        final ClanEventRows.Row handedOver = events.get(5);
        assertEquals(leader.getUniqueId(), handedOver.getActor());
        assertEquals(heir.getUniqueId(), handedOver.getTarget());
        assertEquals(leader.getUniqueId(), events.get(6).getActor());
        assertNull(events.get(6).getTarget());
        assertEquals(leader.getUniqueId(), events.get(7).getActor());
        assertEquals(heir.getUniqueId(), events.get(7).getTarget());
    }

    @Test
    void anAllianceAndItsTrustAreWrittenForBothClans() {
        writer.ally(wolves, bears, null);
        assertEquals(Map.of(2L, false), relations.getAllianceIds(1));
        assertEquals(Map.of(1L, false), relations.getAllianceIds(2));

        writer.setTrust(wolves, bears, true, null);
        assertEquals(Map.of(2L, true), relations.getAllianceIds(1));
        assertEquals(Map.of(1L, true), relations.getAllianceIds(2));

        writer.removeAlliance(wolves, bears, null);
        assertTrue(relations.getAllianceIds(1).isEmpty());
        assertTrue(relations.getAllianceIds(2).isEmpty());

        final List<ClanEventRows.Row> events = ClanEventRows.of(harness.getDatabase(), 1);
        assertEquals(List.of("CREATE", "ALLIANCE_ACCEPT", "TRUST_ACCEPT", "ALLIANCE_REMOVE"),
                events.stream().map(ClanEventRows.Row::getType).toList());
        assertEquals(2L, events.get(1).getTargetClan());
        assertEquals("Bears", events.get(1).getTargetClanName());
    }

    @Test
    void anEnmityStartsEvenAndAKillMovesBothSidesDominance() {
        writer.enemy(wolves, bears, null);
        assertEquals(Map.of(2L, 0), relations.getEnemyIds(1));
        assertEquals(Map.of(1L, 0), relations.getEnemyIds(2));

        writer.killDominance(wolves, new ClanEnemy(bears, 15), bears, new ClanEnemy(wolves, 0), 15);
        assertEquals(Map.of(2L, 15), relations.getEnemyIds(1));

        writer.setDominance(bears, new ClanEnemy(wolves, 5));
        assertEquals(Map.of(1L, 5), relations.getEnemyIds(2));

        writer.removeEnemy(wolves, bears, null);
        assertTrue(relations.getEnemyIds(1).isEmpty());
        assertTrue(relations.getEnemyIds(2).isEmpty());
    }

    @Test
    void aPillageEndsTheEnmityAndIsRecorded() {
        writer.enemy(wolves, bears, null);
        final Pillage pillage = new Pillage(wolves, bears);
        final long now = System.currentTimeMillis();
        pillage.setPillageStartTime(now);
        pillage.setPillageFinishTime(now + 600_000);

        assertTrue(writer.pillage(pillage).join());

        assertTrue(relations.getEnemyIds(1).isEmpty());
        assertTrue(relations.getEnemyIds(2).isEmpty());
        assertEquals(List.of(new StoredPillage(1, 2, now, now + 600_000)), pillageStore.getActivePillages(1));
        assertEquals(List.of("CREATE", "ENEMY", "PILLAGE"), ClanEventRows.types(harness.getDatabase(), 1));
    }

    @Test
    void landIsClaimedAndUnclaimed() {
        writer.claim(wolves, "world/ 0/ 0", null);
        writer.claim(wolves, "world/ 0/ 1", null);
        writer.unclaim(wolves, "world/ 0/ 0", null);

        assertEquals(List.of("world/ 0/ 1"), territories.getTerritoryChunks(1));
        final List<ClanEventRows.Row> events = ClanEventRows.of(harness.getDatabase(), 1);
        assertEquals(List.of("CREATE", "CLAIM", "CLAIM", "UNCLAIM"),
                events.stream().map(ClanEventRows.Row::getType).toList());
        assertEquals("world/ 0/ 0", events.getLast().getChunk());
    }

    @Test
    void anEventThatIsNotAnOpIsRecorded() {
        final PlayerMock inviter = harness.join("Inviter");
        final PlayerMock invited = harness.join("Invited");

        writer.record(ClanEventEntry.of(ClanEventType.INVITE, wolves, inviter.getUniqueId())
                .targetMember(invited.getUniqueId()).build());

        final ClanEventRows.Row invite = ClanEventRows.of(harness.getDatabase(), 1).getLast();
        assertEquals("INVITE", invite.getType());
        assertEquals(inviter.getUniqueId(), invite.getActor());
        assertEquals(invited.getUniqueId(), invite.getTarget());
    }

    @Test
    void propertiesAreQueuedUntilFlushedAndATotalIsStoredAsThisServerHoldsIt() {
        writer.saveProperty(wolves, ClanProperty.POINTS.name(), 3);
        wolves.getProperties().put(ClanProperty.EXPERIENCE.name(), 12.5);
        writer.addToProperty(wolves, ClanProperty.EXPERIENCE.name(), BigDecimal.ONE);
        assertTrue(repository.getProperties(1).isEmpty());

        writer.flushProperties(false);

        final Map<String, String> stored = repository.getProperties(1).intoMap(row -> row.value1(), row -> row.value2());
        assertEquals("3", stored.get(ClanProperty.POINTS.name()));
        assertEquals("12.5", stored.get(ClanProperty.EXPERIENCE.name()));
    }

    @Test
    void energyDrainsByTheLandHeld() {
        wolves.setEnergy(1000);
        wolves.getTerritory().add(new ClanTerritory("world/ 0/ 0"));

        final Map<Long, Integer> left = writer.drainEnergy(List.of(wolves), 1).join();

        assertTrue(left.get(1L) < 1000, "Left " + left);
        assertEquals(left.get(1L), wolves.getEnergy());
    }

    @Test
    void aClanWithoutACoreStoresAnEmptyHome() {
        writer.setCore(wolves, null);

        assertEquals("", repository.getHome(1));
        final ClanEventRows.Row removed = ClanEventRows.of(harness.getDatabase(), 1).getLast();
        assertEquals("SETCORE", removed.getType());
        assertNull(removed.getLocation());
    }

    private Clan created(long id, String name) {
        final Clan clan = new Clan(id);
        clan.setName(name);
        assertTrue(writer.create(clan).join());
        return clan;
    }

    private ClanMember.MemberRank rankOf(ClanMember member) {
        return members.getMembers(1).stream().filter(stored -> stored.getUuid().equals(member.getUuid()))
                .findFirst().orElseThrow().getRank();
    }

}
