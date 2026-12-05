package me.mykindos.betterpvp.clans.clans.repository;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.insurance.InsuranceType;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jooq.DSLContext;
import org.jooq.ExecuteContext;
import org.jooq.ExecuteListener;
import org.jooq.impl.DefaultExecuteListenerProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLANS;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_INSURANCE;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_MEMBERS;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_METADATA;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_PROPERTIES;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_TERRITORY;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENTS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Loading a realm's clans reads them in a fixed number of queries, and gives the same clans as reading each one on its
 * own.
 */
class ClanRealmLoadTest {

    private PluginHarness<Clans, ClansComponent> harness;
    private DSLContext ctx;
    private ClanManager manager;
    private int realm;
    private final AtomicInteger queries = new AtomicInteger();

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        ctx = harness.getDatabase().getDslContext();
        manager = harness.getComponent().clanManager();
        realm = Core.getCurrentRealm().getId();
        ctx.configuration().set(new DefaultExecuteListenerProvider(new ExecuteListener() {
            @Override
            public void executeStart(ExecuteContext context) {
                queries.incrementAndGet();
            }
        }));
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void loadingTheRealmGivesTheSameClansAsReadingEachOne() {
        for (long id = 1; id <= 6; id++) {
            seed(id, realm);
        }
        seed(99, realm + 1000);

        manager.load(manager.readAll().join());
        // The harness's own property mapper is a stand-in that reads nothing, so the clan rows are compared through one
        // that knows the property types
        final ClanRepository typed = RepositoryFixtures.clanRepository(harness.getDatabase(),
                new PropertyMapper(harness.getDatabase()));
        final Map<Long, Clan> built = typed.build(typed.readAll(realm)).stream()
                .collect(Collectors.toMap(Clan::getId, clan -> clan));

        assertEquals(6, manager.getObjects().size());
        assertEquals(manager.getObjects().keySet(), built.keySet());
        assertTrue(manager.getClanById(99L).isEmpty(), "A clan of another realm is not loaded");
        for (long id = 1; id <= 6; id++) {
            final Clan alone = typed.getById(id).orElseThrow();
            final Clan fromRealm = built.get(id);
            assertEquals(alone.getName(), fromRealm.getName());
            assertEquals(alone.getCore().getPosition(), fromRealm.getCore().getPosition());
            assertEquals(Map.copyOf(alone.getProperties().getMap()), Map.copyOf(fromRealm.getProperties().getMap()));
            assertEquals(3, fromRealm.getProperties().getMap().size());
            assertEquals(alone.getCore().getVault().serialize(), fromRealm.getCore().getVault().serialize());
            assertEquals(alone.getCore().getMailbox().serialize(), fromRealm.getCore().getMailbox().serialize());
            assertFalse(fromRealm.getCore().getVault().getContents().isEmpty());

            final Clan loaded = manager.getClanById(id).orElseThrow();
            assertEquals(alone.getName(), loaded.getName());
            assertEquals(describe(harness.getComponent().clanMemberStore().getMembers(id)), describe(loaded.getMembers()));
            assertEquals(harness.getComponent().clanTerritoryStore().getTerritory(alone), loaded.getTerritory());
            assertEquals(harness.getComponent().clanRelationStore().getAllianceIds(id), loaded.getAlliances().stream()
                    .collect(Collectors.toMap(alliance -> alliance.getClan().getId(), ClanAlliance::isTrusted)));
            assertEquals(harness.getComponent().clanRelationStore().getEnemyIds(id), loaded.getEnemies().stream()
                    .collect(Collectors.toMap(enemy -> enemy.getClan().getId(), enemy -> (int) enemy.getDominance())));
            assertEquals(harness.getComponent().clanInsuranceStore().getInsurance(alone), loaded.getInsurance());
        }
        final Clan second = manager.getClanById(2L).orElseThrow();
        assertEquals(List.of(1L), second.getAlliances().stream().map(alliance -> alliance.getClan().getId()).toList());
        assertEquals(2, second.getMembers().size());
    }

    @Test
    void loadingTheRealmTakesTheSameQueriesHoweverManyClansItHas() {
        seed(1, realm);
        seed(2, realm);
        assertEquals(8, queriesToLoad());

        for (long id = 3; id <= 20; id++) {
            seed(id, realm);
        }
        assertEquals(8, queriesToLoad());
        assertEquals(20, manager.getObjects().size());
    }

    private int queriesToLoad() {
        queries.set(0);
        manager.load(manager.readAll().join());
        return queries.get();
    }

    /** A clan with two members, properties, a vault and mailbox, territory, insurance and ties to the clan before it. */
    private void seed(long id, int clanRealm) {
        final Clan clan = new Clan(id);
        clan.getCore().getVault().getContents().put(0, new ItemStack(Material.DIAMOND, (int) id));
        clan.getCore().getMailbox().getContents().add(new ItemStack(Material.EMERALD, (int) id));
        ctx.insertInto(CLANS).set(CLANS.ID, id).set(CLANS.REALM, clanRealm).set(CLANS.NAME, "Clan" + id)
                .set(CLANS.HOME, "").execute();
        ctx.insertInto(CLAN_METADATA).set(CLAN_METADATA.CLAN, id).set(CLAN_METADATA.BANNER, "")
                .set(CLAN_METADATA.VAULT, clan.getCore().getVault().serialize())
                .set(CLAN_METADATA.MAILBOX, clan.getCore().getMailbox().serialize()).execute();
        for (String property : List.of("POINTS", "ENERGY", "BALANCE")) {
            ctx.insertInto(CLAN_PROPERTIES).set(CLAN_PROPERTIES.CLAN, id).set(CLAN_PROPERTIES.PROPERTY, property)
                    .set(CLAN_PROPERTIES.VALUE, String.valueOf(id * 10)).execute();
        }
        for (int member = 0; member < 2; member++) {
            final String uuid = UUID.randomUUID().toString();
            ctx.insertInto(CLIENTS).set(CLIENTS.ID, id * 10 + member).set(CLIENTS.UUID, uuid)
                    .set(CLIENTS.NAME, "Player" + id + member).execute();
            ctx.insertInto(CLAN_MEMBERS).set(CLAN_MEMBERS.CLAN, id).set(CLAN_MEMBERS.MEMBER, uuid)
                    .set(CLAN_MEMBERS.RANK, member == 0 ? "LEADER" : "RECRUIT").set(CLAN_MEMBERS.REALM, clanRealm)
                    .execute();
        }
        for (int chunk = 0; chunk < 3; chunk++) {
            ctx.insertInto(CLAN_TERRITORY).set(CLAN_TERRITORY.CLAN, id).set(CLAN_TERRITORY.CHUNK, "world/" + id + "/" + chunk)
                    .set(CLAN_TERRITORY.REALM, clanRealm).execute();
        }
        for (int block = 0; block < 2; block++) {
            ctx.insertInto(CLAN_INSURANCE).set(CLAN_INSURANCE.CLAN, id)
                    .set(CLAN_INSURANCE.INSURANCE_TYPE, InsuranceType.values()[0].name())
                    .set(CLAN_INSURANCE.MATERIAL, Material.STONE.name()).set(CLAN_INSURANCE.DATA, "")
                    .set(CLAN_INSURANCE.TIME, 1000L - block).set(CLAN_INSURANCE.X, (int) id)
                    .set(CLAN_INSURANCE.Y, block).set(CLAN_INSURANCE.Z, 0).execute();
        }
        if (id > 1 && clanRealm == realm) {
            final ClanRelationStore relations = harness.getComponent().clanRelationStore();
            relations.saveClanAlliance(clan, new ClanAlliance(new Clan(id - 1), id % 2 == 0));
            relations.saveClanEnemy(new Clan(id - 1), new ClanEnemy(clan, (int) id));
        }
    }

    private static Map<UUID, String> describe(List<ClanMember> members) {
        final Map<UUID, String> described = new HashMap<>();
        members.forEach(member -> described.put(member.getUuid(), member.getRank() + " " + member.getClientName()));
        return described;
    }

}
