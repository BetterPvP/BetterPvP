package me.mykindos.betterpvp.clans.clans.repository;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.components.clans.data.ClanTerritory;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What {@link ClanRepository} writes, it reads back the same, against the clans migrations on a real Postgres.
 */
class ClanRepositoryTest {

    private PluginHarness<Clans, ClansComponent> harness;
    private ClanRepository repository;
    private ClanMemberStore members;
    private ClanRelationStore relations;
    private ClanTerritoryStore territories;
    private long nextId = 1;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        repository = harness.getComponent().clanRepository();
        members = harness.getComponent().clanMemberStore();
        relations = harness.getComponent().clanRelationStore();
        territories = harness.getComponent().clanTerritoryStore();
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void aSavedClanIsReadBackWithItsMembers() {
        final PlayerMock leader = harness.join("Leader");
        final PlayerMock recruit = harness.join("Recruit");
        final Clan clan = clan("Wolves");
        clan.getMembers().add(new ClanMember(leader.getUniqueId(), ClanMember.MemberRank.LEADER, "Leader"));
        clan.getMembers().add(new ClanMember(recruit.getUniqueId(), ClanMember.MemberRank.RECRUIT, "Recruit"));

        repository.save(clan);

        assertEquals(List.of(clan.getId()), repository.getIds());
        assertEquals("Wolves", repository.getName(clan.getId()).orElseThrow());
        assertEquals("Wolves", repository.getById(clan.getId()).orElseThrow().getName());
        assertEquals("", repository.getHome(clan.getId()));
        assertEquals(Map.of(leader.getUniqueId(), ClanMember.MemberRank.LEADER,
                        recruit.getUniqueId(), ClanMember.MemberRank.RECRUIT),
                ranks(members.getMembers(clan.getId())));
        assertEquals("Recruit", members.getMembers(clan).stream()
                .filter(member -> member.getUuid().equals(recruit.getUniqueId())).findFirst().orElseThrow()
                .getClientName());
    }

    @Test
    void aMemberCanBePromotedAndRemoved() {
        final PlayerMock leader = harness.join("Leader");
        final PlayerMock recruit = harness.join("Recruit");
        final Clan clan = clan("Wolves");
        final ClanMember member = new ClanMember(recruit.getUniqueId(), ClanMember.MemberRank.RECRUIT, "Recruit");
        clan.getMembers().add(new ClanMember(leader.getUniqueId(), ClanMember.MemberRank.LEADER, "Leader"));
        repository.save(clan);
        members.saveClanMember(clan, member);

        member.setRank(ClanMember.MemberRank.ADMIN);
        members.updateClanMemberRank(clan, member);
        assertEquals(ClanMember.MemberRank.ADMIN, ranks(members.getMembers(clan)).get(recruit.getUniqueId()));

        members.deleteClanMember(clan, member);
        assertEquals(Map.of(leader.getUniqueId(), ClanMember.MemberRank.LEADER), ranks(members.getMembers(clan)));
    }

    @Test
    void anUnknownClanReadsAsAbsent() {
        assertTrue(repository.getById(404).isEmpty());
        assertTrue(repository.getName(404).isEmpty());
        assertNull(repository.getMetadata(404));
        assertEquals("", repository.getHome(404));
        assertTrue(members.getMembers(404).isEmpty());
    }

    @Test
    void deletingAClanTakesItsRowsWithIt() {
        final Clan clan = saved("Wolves");
        territories.saveClanTerritory(clan, "world/0/0");

        repository.delete(clan);

        assertTrue(repository.getIds().isEmpty());
        assertNull(repository.getMetadata(clan.getId()));
        assertTrue(territories.getTerritoryChunks(clan.getId()).isEmpty());
    }

    @Test
    void aRenameIsStored() {
        final Clan clan = saved("Wolves");

        clan.setName("Bears");
        repository.updateClanName(clan);

        assertEquals("Bears", repository.getName(clan.getId()).orElseThrow());
    }

    @Test
    void territoryIsClaimedAndUnclaimedByChunk() {
        final Clan clan = saved("Wolves");

        territories.saveClanTerritory(clan, "world/0/0");
        territories.saveClanTerritory(clan, "world/0/1");
        territories.deleteClanTerritory(clan, "world/0/0");

        assertEquals(List.of("world/0/1"), territories.getTerritoryChunks(clan.getId()));
        assertEquals(List.of(new ClanTerritory("world/0/1")), territories.getTerritory(clan));
    }

    @Test
    void anAllianceKeepsItsTrust() {
        final Clan wolves = saved("Wolves");
        final Clan bears = saved("Bears");
        final ClanAlliance alliance = new ClanAlliance(bears, false);

        relations.saveClanAlliance(wolves, alliance);
        assertEquals(Map.of(bears.getId(), false), relations.getAllianceIds(wolves.getId()));

        alliance.setTrusted(true);
        relations.saveTrust(wolves, alliance);
        assertEquals(Map.of(bears.getId(), true), relations.getAllianceIds(wolves.getId()));

        relations.deleteClanAlliance(wolves, alliance);
        assertTrue(relations.getAllianceIds(wolves.getId()).isEmpty());
    }

    @Test
    void anEnmityKeepsItsDominance() {
        final Clan wolves = saved("Wolves");
        final Clan bears = saved("Bears");
        final ClanEnemy enemy = new ClanEnemy(bears, 10);

        relations.saveClanEnemy(wolves, enemy);
        enemy.setDominance(35);
        relations.updateDominance(wolves, enemy);
        assertEquals(Map.of(bears.getId(), 35), relations.getEnemyIds(wolves.getId()));

        relations.deleteClanEnemy(wolves, enemy);
        assertTrue(relations.getEnemyIds(wolves.getId()).isEmpty());
    }

    @Test
    void queuedPropertiesAreWrittenInOneBatchWithoutTheBalance() {
        final Clan clan = saved("Wolves");

        repository.saveProperty(clan, ClanProperty.POINTS.name(), 12);
        repository.saveProperty(clan, ClanProperty.POINTS.name(), 15);
        repository.saveProperty(clan, ClanProperty.BALANCE.name(), 500);
        assertTrue(repository.getProperties(clan.getId()).isEmpty(), "Nothing is written until the batch runs");
        repository.processPropertyUpdates(false);

        final Map<String, String> stored = repository.getProperties(clan.getId()).intoMap(
                record -> record.value1(), record -> record.value2());
        assertEquals(Map.of(ClanProperty.POINTS.name(), "15"), stored);
    }

    @Test
    void propertiesQueuedForADeletedClanAreDropped() {
        final Clan clan = saved("Wolves");
        repository.saveProperty(clan, ClanProperty.POINTS.name(), 12);

        repository.forgetQueuedProperties(clan);
        repository.processPropertyUpdates(false);

        assertTrue(repository.getProperties(clan.getId()).isEmpty());
    }

    @Test
    void forgettingOneClanKeepsTheQueuedPropertiesOfAClanWhoseIdItPrefixes() {
        final List<Clan> clans = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            final Clan clan = saved("Clan" + i);
            clans.add(clan);
            repository.saveProperty(clan, ClanProperty.POINTS.name(), i);
        }
        final Clan forgotten = clans.getFirst();
        final Clan prefixed = clans.stream().filter(clan -> clan.getId() == forgotten.getId() * 10 + 1).findFirst().orElseThrow();

        repository.forgetQueuedProperties(forgotten);
        repository.processPropertyUpdates(false);

        assertTrue(repository.getProperties(forgotten.getId()).isEmpty());
        for (Clan clan : clans.subList(1, clans.size())) {
            assertEquals(String.valueOf(clans.indexOf(clan)), repository.getProperties(clan.getId())
                    .intoMap(record -> record.value1(), record -> record.value2()).get(ClanProperty.POINTS.name()));
        }
        assertEquals(1, repository.getProperties(prefixed.getId()).size());
    }

    @Test
    void theManagerLoadsEveryClanWithItsRelations() {
        final PlayerMock leader = harness.join("Leader");
        final Clan wolves = clan("Wolves");
        wolves.getMembers().add(new ClanMember(leader.getUniqueId(), ClanMember.MemberRank.LEADER, "Leader"));
        repository.save(wolves);
        final Clan bears = saved("Bears");
        final Clan crows = saved("Crows");
        territories.saveClanTerritory(wolves, "world/3/4");
        relations.saveClanAlliance(wolves, new ClanAlliance(bears, true));
        relations.saveClanEnemy(wolves, new ClanEnemy(crows, 20));

        final ClanManager manager = harness.getComponent().clanManager();
        manager.load(manager.readAll().join());

        final Clan loaded = manager.getClanByName("wolves").orElseThrow();
        assertEquals(wolves.getId(), loaded.getId());
        assertEquals(List.of(new ClanTerritory("world/3/4")), loaded.getTerritory());
        assertEquals(List.of(leader.getUniqueId()), loaded.getMembers().stream().map(ClanMember::getUuid).toList());
        assertEquals(bears.getId(), loaded.getAlliances().getFirst().getClan().getId());
        assertTrue(loaded.getAlliances().getFirst().isTrusted());
        assertEquals(crows.getId(), loaded.getEnemies().getFirst().getClan().getId());
        assertEquals(20, loaded.getEnemies().getFirst().getDominance());
        assertEquals(loaded, manager.expensiveGetClanByPlayer(leader).orElseThrow());
        assertFalse(manager.getClanByName("Foxes").isPresent());
    }

    private Clan clan(String name) {
        final Clan clan = new Clan(nextId++);
        clan.setName(name);
        return clan;
    }

    private Clan saved(String name) {
        final Clan clan = clan(name);
        repository.save(clan);
        return clan;
    }

    private static Map<UUID, ClanMember.MemberRank> ranks(List<ClanMember> members) {
        return members.stream().collect(Collectors.toMap(ClanMember::getUuid, ClanMember::getRank));
    }

}
