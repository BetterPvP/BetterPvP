package me.mykindos.betterpvp.core.client.repository;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.punishments.PunishmentRepository;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.client.stats.StatBuilder;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.FixedConfig;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Pins what ClientSQLLayer reads and writes, against a real database with core's migrations. */
@DisplayName("Reading and writing clients")
class ClientSQLLayerTest {

    private static final Realm REALM = new Realm(1, new Server(0, "Champions"), new Season(0, "Legacy", LocalDate.now()));

    private static Realm previousRealm;
    private static Database database;
    private static ClientSQLLayer layer;
    private static ClientLoads loads;
    private static ClientWrites writes;

    @BeforeAll
    static void start() {
        database = TestPostgres.create(null, "client_layer");
        database.getDslContext().execute("INSERT INTO realms (id, server, season) VALUES (1, 0, 0), (2, 1, 0)");
        database.getDslContext().execute("INSERT INTO property_map (property, type) VALUES ('TEST_FLAG', 'boolean'), ('TEST_COUNT', 'int')");
        previousRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(REALM);

        writes = writes(database, true);
        loads = new ClientLoads(database, new PropertyMapper(database), mock(StatBuilder.class), mock(RealmManager.class),
                mock(PunishmentRepository.class));
        layer = new ClientSQLLayer(database, writes);
    }

    @AfterAll
    static void stop() {
        Core.setCurrentRealm(previousRealm);
    }

    private static ClientWrites writes(Database database, boolean statsEnabled) {
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("stats.enabled", statsEnabled);
        return new ClientWrites(database, FixedConfig.of(ClientConfig.read(config)));
    }

    private static Client created(String name) {
        return layer.create(UUID.randomUUID(), name);
    }

    private static UUID uuid(Client client) {
        return UUID.fromString(client.getUuid());
    }

    @Test
    @DisplayName("a created client reads back by id and by name, ignoring case")
    void createdClientReadsBack() {
        final Client client = created("Alexandra");

        assertTrue(client.isNewClient());
        final Client byUuid = loads.byUuid(uuid(client)).orElseThrow();
        assertEquals(client.getId(), byUuid.getId());
        assertEquals("Alexandra", byUuid.getName());
        assertEquals(Rank.PLAYER, byUuid.getRank());
        assertFalse(byUuid.isNewClient());
        assertEquals(client.getId(), loads.byName("alexandra").orElseThrow().getId());
    }

    @Test
    @DisplayName("an unknown or missing id or name reads as no client")
    void unknownClientsAreEmpty() {
        assertTrue(loads.byUuid(UUID.randomUUID()).isEmpty());
        assertTrue(loads.byName("NobodyByThisName").isEmpty());
        assertTrue(loads.byUuid((UUID) null).isEmpty());
        assertTrue(loads.byName((String) null).isEmpty());
    }

    @Test
    @DisplayName("the total counts every stored client")
    void totalCountsClients() {
        final int before = layer.getTotalClients();

        created("Counted1");
        created("Counted2");

        assertEquals(before + 2, layer.getTotalClients());
    }

    @Test
    @DisplayName("a stored rank is read back, and an unknown one reads as a player")
    void ranksReadBack() {
        final Client moderator = created("Moddy");
        final Client unknown = created("Oddrank");
        database.getDslContext().execute("UPDATE clients SET rank = 'MODERATOR' WHERE uuid = ?", moderator.getUuid());
        database.getDslContext().execute("UPDATE clients SET rank = 'NOT_A_RANK' WHERE uuid = ?", unknown.getUuid());

        assertEquals(Rank.MODERATOR, loads.byUuid(uuid(moderator)).orElseThrow().getRank());
        assertEquals(Rank.PLAYER, loads.byUuid(uuid(unknown)).orElseThrow().getRank());
    }

    @Test
    @DisplayName("saving a client frees its name from any other client still holding it")
    void savingFreesTheName() {
        final Client first = created("Takenname");
        final Client second = created("Takenname");

        assertEquals("Takenname", loads.byUuid(uuid(second)).orElseThrow().getName());
        assertTrue(loads.byUuid(uuid(first)).orElseThrow().getName().startsWith("Takenname-"));
    }

    @Test
    @DisplayName("ignores are saved, read with the client, and removed")
    void ignoresRoundTrip() {
        final Client client = created("Ignorer");
        final Client ignored = created("Ignored");

        layer.saveIgnore(client, ignored);
        assertEquals(Set.of(uuid(ignored)), loads.byUuid(uuid(client)).orElseThrow().getIgnores());

        layer.removeIgnore(client, ignored);
        assertEquals(Set.of(), loads.byUuid(uuid(client)).orElseThrow().getIgnores());
    }

    @Test
    @DisplayName("a client property waits in the queue until flushed, the latest value wins, and it loads back")
    void clientPropertiesQueueThenWrite() {
        final Client client = created("Propertied");

        writes.saveProperty(client, "TEST_FLAG", false, null);
        writes.saveProperty(client, "TEST_FLAG", true, null);
        assertEquals(Set.of("TEST_FLAG"), writes.pendingClientProperties(uuid(client)));
        assertEquals(0, database.getDslContext().fetchCount(database.getDslContext()
                .selectFrom("client_properties").where("client = ?", client.getId())));

        writes.flush(uuid(client), false).join();

        assertEquals(Set.of(), writes.pendingClientProperties(uuid(client)));
        final Client loaded = loads.byUuid(uuid(client)).orElseThrow();
        assertEquals(Optional.of(true), loaded.getProperty("TEST_FLAG"));
    }

    @Test
    @DisplayName("gamer properties are written and read for the current realm only")
    void gamerPropertiesArePerRealm() {
        final Client client = created("Realmed");
        assertFalse(loads.hasCurrentRealmGamerProperties(client.getId()));

        writes.saveGamerProperty(client.getGamer(), "TEST_COUNT", 5, null);
        writes.flushAll(false).join();
        database.getDslContext().execute("INSERT INTO gamer_properties (client, realm, property, value) VALUES (?, 2, 'TEST_COUNT', '9')",
                client.getId());

        assertTrue(loads.hasCurrentRealmGamerProperties(client.getId()));
        final Client loaded = loads.byUuid(uuid(client)).orElseThrow();
        assertEquals(Optional.of(5), loaded.getGamer().getProperty("TEST_COUNT"));
    }

    @Test
    @DisplayName("stat gains add to the stored total rather than replacing it")
    void statGainsAddUp() {
        final Client client = created("Counter");
        final IStat kills = mock(IStat.class);
        when(kills.getStatType()).thenReturn("pin_kills");

        writes.flushStats(Set.of(withGains(client, Map.of(kills, 5L))), REALM).join();
        writes.flushStats(Set.of(withGains(client, Map.of(kills, 3L))), REALM).join();

        assertEquals(8L, storedStat(client, "pin_kills"));
    }

    @Test
    @DisplayName("stat gains upsert on the hash of their type and data, one total per player and stat")
    void statGainsUpsertOnTheNarrowKey() {
        final Client first = created("KeyedOne");
        final Client second = created("KeyedTwo");
        final IStat kills = mock(IStat.class);
        when(kills.getStatType()).thenReturn("pin_keyed_kills");
        when(kills.getJsonData()).thenReturn(new JSONObject().put("clanName", "Red").put("clanId", 5));

        layer.processStatUpdates(Set.of(withGains(first, Map.of(kills, 2L)), withGains(second, Map.of(kills, 6L))), REALM).join();
        layer.processStatUpdates(Set.of(withGains(first, Map.of(kills, 1L))), REALM).join();

        assertEquals(3L, storedStat(first, "pin_keyed_kills"));
        assertEquals(6L, storedStat(second, "pin_keyed_kills"));
        assertEquals(2, database.getDslContext().fetchCount(database.getDslContext().selectFrom("client_stat_totals")
                .where("stat_type = 'pin_keyed_kills' AND stat_key = stat_key(stat_type, stat_data)")));
        assertEquals(0, database.getDslContext().fetchCount(database.getDslContext().selectFrom("client_stats")));
    }

    @Test
    @DisplayName("one flush of many players writes every queued client and gamer property, and only those")
    void aFlushOfManyPlayersWritesEveryQueuedRow() {
        final Map<String, String> expected = new HashMap<>();
        final List<Client> clients = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            final Client client = created("Batched" + i);
            clients.add(client);
            layer.saveProperty(client, "TEST_FLAG", i % 2 == 0);
            layer.saveProperty(client, "TEST_NOTE", "note " + i);
            layer.saveGamerProperty(client.getGamer(), "TEST_COUNT", i);
            expected.put(client.getId() + "/TEST_FLAG", String.valueOf(i % 2 == 0));
            expected.put(client.getId() + "/TEST_NOTE", "note " + i);
            expected.put(client.getId() + "/1/TEST_COUNT", String.valueOf(i));
        }
        // An earlier value is overwritten, not added alongside
        layer.saveProperty(clients.getFirst(), "TEST_NOTE", "changed");
        expected.put(clients.getFirst().getId() + "/TEST_NOTE", "changed");

        layer.processPropertyUpdates(false).join();

        final List<Long> ids = clients.stream().map(Client::getId).toList();
        final Map<String, String> stored = new HashMap<>();
        database.getDslContext().resultQuery("SELECT client, property, value FROM client_properties WHERE client = ANY(?)",
                        (Object) ids.toArray(Long[]::new))
                .forEach(row -> stored.put(row.get(0) + "/" + row.get(1), row.get(2, String.class)));
        database.getDslContext().resultQuery("SELECT client, realm, property, value FROM gamer_properties WHERE client = ANY(?)",
                        (Object) ids.toArray(Long[]::new))
                .forEach(row -> stored.put(row.get(0) + "/" + row.get(1) + "/" + row.get(2), row.get(3, String.class)));
        assertEquals(expected, stored);
    }

    @Test
    @DisplayName("two gains in one flush that reach the same total add up rather than failing the flush")
    void gainsForTheSameTotalInOneFlushAddUp() {
        final Client client = created("Twice");
        final IStat first = mock(IStat.class);
        when(first.getStatType()).thenReturn("pin_twice");
        when(first.getJsonData()).thenReturn(new JSONObject("{\"a\": 1, \"b\": 2}"));
        final IStat reordered = mock(IStat.class);
        when(reordered.getStatType()).thenReturn("pin_twice");
        when(reordered.getJsonData()).thenReturn(new JSONObject("{\"b\": 2, \"a\": 1}"));

        layer.processStatUpdates(Set.of(withGains(client, Map.of(first, 2L, reordered, 3L))), REALM).join();

        assertEquals(5L, storedStat(client, "pin_twice"));
    }

    @Test
    @DisplayName("with stats switched off, gains are not written")
    void disabledStatsAreNotWritten() {
        final Client client = created("Uncounted");
        final IStat kills = mock(IStat.class);
        when(kills.getStatType()).thenReturn("pin_off_kills");

        writes(database, false).flushStats(Set.of(withGains(client, Map.of(kills, 5L))), REALM).join();

        assertEquals(0, database.getDslContext().fetchCount(database.getDslContext()
                .selectFrom("client_stat_totals").where("client = ?", client.getId())));
    }

    @Test
    @DisplayName("a name change renames the client, keeps the old name in history and frees the new name")
    void nameChangeKeepsHistory() {
        final Client client = created("Oldname");
        final Client holder = created("Newname");

        layer.updateClientName(client, "Newname");

        assertEquals("Newname", loads.byUuid(uuid(client)).orElseThrow().getName());
        assertTrue(layer.getPreviousNames(client).contains("Oldname"));
        assertNotEquals("Newname", loads.byUuid(uuid(holder)).orElseThrow().getName());
    }

    @Test
    @DisplayName("an address is recorded once per client however often it is seen")
    void addressesAreUpserted() {
        final Client client = created("Addressed");

        layer.saveClientAddress(client, "hash-a");
        layer.saveClientAddress(client, "hash-a");
        layer.saveClientAddress(client, "hash-b");

        assertEquals(2, database.getDslContext().fetchCount(database.getDslContext()
                .selectFrom("client_ips").where("client = ?", client.getId())));
    }

    /** The client as the stat flush sees it, holding {@code gains} unsaved. */
    private static Client withGains(Client client, Map<IStat, Long> gains) {
        final Client view = mock(Client.class);
        final StatContainer container = mock(StatContainer.class);
        when(view.getStatContainer()).thenReturn(container);
        when(container.getClient()).thenReturn(client);
        when(container.takeUnsaved()).thenReturn(gains);
        return view;
    }

    private static long storedStat(Client client, String type) {
        return database.getDslContext().fetchValue(
                "SELECT stat FROM get_client_stats(?) WHERE stattype = ?", client.getId(), type) instanceof Number number
                ? number.longValue() : -1;
    }
}
