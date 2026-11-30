package me.mykindos.betterpvp.clans.clans.repository;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.loot.serialization.LootEntryRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

/**
 * A clan's members are read back from Postgres with their own UUIDs, ranks and names.
 */
class ClanMembersLoadTest {

    private PluginHarness<Clans, CoreServices> harness;
    private ClanRepository repository;
    private ClanMemberStore memberStore;

    @BeforeEach
    void setUp() {
        // Clans registers these as it loads, and the registry outlives each test's server
        LootEntryRegistry.unregister("given_clan_energy");
        LootEntryRegistry.unregister("dropped_clan_energy");
        // Only the database with the clans migrations is needed, so no Clans feature is built
        harness = PluginHarness.of(Clans.class)
                .migrations("classpath:clans-migrations/postgres/", "clans")
                .boot((plugin, core) -> core, core -> Map.of());
        repository = RepositoryFixtures.clanRepository(harness.getDatabase(),
                new PropertyMapper(harness.getDatabase()), mock(LogRepository.class));
        memberStore = RepositoryFixtures.clanMemberStore(harness.getDatabase());
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void aClansMembersLoadWithTheirOwnUuidsRanksAndNames() {
        final PlayerMock leader = harness.join("Leader");
        final PlayerMock recruit = harness.join("Recruit");
        final Clan clan = new Clan(1);
        clan.setName("Wolves");
        clan.getMembers().add(new ClanMember(leader.getUniqueId(), ClanMember.MemberRank.LEADER, "Leader"));
        clan.getMembers().add(new ClanMember(recruit.getUniqueId(), ClanMember.MemberRank.RECRUIT, "Recruit"));
        repository.save(clan);

        final List<ClanMember> members = memberStore.getMembers(clan.getId());

        assertEquals(Map.of(leader.getUniqueId(), "LEADER Leader", recruit.getUniqueId(), "RECRUIT Recruit"),
                describe(members));
        assertEquals(describe(members), describe(memberStore.getMembers(clan)));
    }

    private static Map<UUID, String> describe(List<ClanMember> members) {
        final Map<UUID, String> described = new HashMap<>();
        members.forEach(member -> described.put(member.getUuid(), member.getRank() + " " + member.getClientName()));
        return described;
    }

}
