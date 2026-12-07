package me.mykindos.betterpvp.core.logging.item;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.logging.CachedLog;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import org.jooq.Record;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@DisplayName("The item trail in item_events")
class ItemEventRepositoryTest {

    private static final int REALM = 3;
    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    private static final UUID SWORD = UUID.fromString("5f0c9a2e-1111-4d6e-9a3b-aaaaaaaaaaaa");
    private static final UUID AXE = UUID.fromString("5f0c9a2e-2222-4d6e-9a3b-bbbbbbbbbbbb");
    private static final UUID ALICE = UUID.fromString("0a11ce00-0000-4000-8000-000000000001");
    private static final UUID BOB = UUID.fromString("0b0b0000-0000-4000-8000-000000000002");

    private Realm originalRealm;
    private Database database;
    private ItemEventRepository repository;

    @BeforeEach
    void setUp() {
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(REALM, new Server(1, "camp-1"), new Season(1, "test", LocalDate.now())));
        database = TestPostgres.create(null, "item_events");
        repository = new ItemEventRepository(database);
        database.getDslContext().execute("INSERT INTO clients (id, uuid, name) VALUES (101, ?, 'Alice'), (102, ?, 'Bob')",
                ALICE.toString(), BOB.toString());
    }

    @AfterEach
    void tearDown() {
        Core.setCurrentRealm(originalRealm);
        TestPostgres.close(database);
    }

    @Test
    @DisplayName("an item's trail comes back newest first, in the context the item formatters read")
    void anItemsTrailReadsLikeItsOldLogs() {
        repository.insert(List.of(
                event(SWORD, ItemAction.CONTAINER_STORE, 3, ALICE, null, "CHEST", null),
                event(SWORD, ItemAction.DEATH_PLAYER, 2, ALICE, BOB, null, "Bob, Carol"),
                event(SWORD, ItemAction.INVENTORY_MOVE, 1, null, null, "HOPPER", "(world, 4, 5, 6)"),
                event(AXE, ItemAction.DROP, 0, ALICE, null, null, null)));

        final List<CachedLog> trail = repository.trail(LogContext.ITEM, SWORD.toString());

        assertEquals(List.of("ITEM_INVENTORY_MOVE", "ITEM_DEATH_PLAYER", "ITEM_CONTAINER_STORE"),
                trail.stream().map(CachedLog::getAction).toList());
        assertEquals(NOW.minusSeconds(1).toEpochMilli(), trail.getFirst().getTimestamp());
        assertEquals(Map.of(LogContext.ITEM, SWORD.toString(), LogContext.ITEM_NAME, "core:sword",
                LogContext.SERVER, "camp-1", LogContext.LOCATION, "(world, 1, 64, -2)", LogContext.BLOCK, "HOPPER",
                LogContext.CURRENT_LOCATION, "(world, 1, 64, -2)", LogContext.NEW_LOCATION, "(world, 4, 5, 6)"),
                trail.getFirst().getContext());
        assertEquals("Alice", trail.get(1).getContext().get(LogContext.VICTIM));
        assertEquals("Bob", trail.get(1).getContext().get(LogContext.KILLER));
        assertEquals(BOB.toString(), trail.get(1).getContext().get(LogContext.TARGET_CLIENT));
        assertEquals("Bob, Carol", trail.get(1).getContext().get(LogContext.CONTRIBUTORS));
        assertEquals("CHEST", trail.get(2).getContext().get(LogContext.BLOCK));
        assertEquals("Alice", trail.get(2).getContext().get(LogContext.CLIENT_NAME));
    }

    @Test
    @DisplayName("a player's steps are found by who took them and, separately, by who they were done to")
    void aPlayersStepsAreFoundBothWays() {
        repository.insert(List.of(
                event(SWORD, ItemAction.CLEAR, 2, ALICE, BOB, null, null),
                event(AXE, ItemAction.PICKUP, 1, BOB, null, null, null)));

        assertEquals(List.of("ITEM_CLEAR"), actions(repository.trail(LogContext.CLIENT, ALICE.toString())));
        assertEquals(List.of("ITEM_PICKUP"), actions(repository.trail(LogContext.CLIENT, BOB.toString())));
        assertEquals(List.of("ITEM_CLEAR"), actions(repository.trail(LogContext.TARGET_CLIENT, BOB.toString())));
        assertEquals(List.of(), repository.trail(LogContext.CLIENT_NAME, "Alice"), "only ids are looked up");
        assertEquals(List.of(), repository.trail(LogContext.CLIENT, "Alice"), "a name is not an id");
    }

    @Test
    @DisplayName("only this realm's steps are read, and a player who never joined shows by id")
    void onlyThisRealmIsRead() {
        final UUID stranger = UUID.randomUUID();
        repository.insert(List.of(
                new ItemEvent(NOW, REALM + 1, SWORD, "core:sword", ItemAction.DROP, ALICE, null, null, null, null,
                        null, null, null, null),
                event(SWORD, ItemAction.SPAWN, 0, stranger, null, null, null)));

        final List<CachedLog> trail = repository.trail(LogContext.ITEM, SWORD.toString());

        assertEquals(List.of("ITEM_SPAWN"), actions(trail));
        assertEquals(stranger.toString(), trail.getFirst().getContext().get(LogContext.CLIENT_NAME));
        assertNull(trail.getFirst().getContext().get(LogContext.TARGET_CLIENT));
    }

    @Test
    @DisplayName("items are found by part of their id, case ignored, most recently seen first, once each")
    void itemsAreFoundByPartOfTheirId() {
        repository.insert(List.of(
                event(SWORD, ItemAction.PICKUP, 3, ALICE, null, null, null),
                event(SWORD, ItemAction.DROP, 2, ALICE, null, null, null),
                event(AXE, ItemAction.PICKUP, 1, ALICE, null, null, null),
                new ItemEvent(NOW, REALM + 1, UUID.fromString("5f0c9a2e-3333-4d6e-9a3b-cccccccccccc"),
                        "core:bow", ItemAction.DROP, null, null, null, null, null, null, null, null, null)));

        final ItemEventRepository.ItemMatch sword = new ItemEventRepository.ItemMatch(SWORD.toString(), "core:sword");
        final ItemEventRepository.ItemMatch axe = new ItemEventRepository.ItemMatch(AXE.toString(), "core:axe");
        assertEquals(List.of(sword), repository.findItems(SWORD.toString(), 11));
        assertEquals(List.of(sword), repository.findItems("AAAAAAAA", 11));
        assertEquals(List.of(axe, sword), repository.findItems("5F0C9A2E", 11), "this realm's only");
        assertEquals(List.of(axe), repository.findItems("5f0c9a2e", 1));
        assertEquals(List.of(), repository.findItems("ffffffff", 11));
    }

    @Test
    @DisplayName("a step keeps every part it was given, and the parts it wasn't given stay empty")
    void aStepIsStoredWhole() {
        repository.insert(List.of(
                new ItemEvent(NOW, 3, SWORD, "core:sword", ItemAction.DEATH_PLAYER, ALICE, BOB, "camp-1", "world",
                        1, 64, -2, "CHEST", "Bob, Carol"),
                new ItemEvent(NOW.minusSeconds(1), 3, SWORD, "core:sword", ItemAction.DESPAWN, null, null, null, null,
                        null, null, null, null, null)));

        final List<Record> rows = database.getDslContext().fetch("""
                SELECT occurred, realm, item_uuid, item_key, action::text, player_id, other_player_id, server, world,
                       x, y, z, container_type, detail
                FROM item_events ORDER BY occurred DESC""");

        assertEquals(2, rows.size());
        final Record full = rows.getFirst();
        assertEquals(NOW, full.get(0, OffsetDateTime.class).toInstant());
        assertEquals(List.of(3, SWORD, "core:sword", "DEATH_PLAYER", ALICE, BOB, "camp-1", "world", 1, 64, -2,
                "CHEST", "Bob, Carol"), List.of(full.get(1, Integer.class), full.get(2, UUID.class),
                full.get(3, String.class), full.get(4, String.class), full.get(5, UUID.class), full.get(6, UUID.class),
                full.get(7, String.class), full.get(8, String.class), full.get(9, Integer.class),
                full.get(10, Integer.class), full.get(11, Integer.class), full.get(12, String.class),
                full.get(13, String.class)));
        final Record bare = rows.get(1);
        assertEquals("DESPAWN", bare.get(4, String.class));
        for (int column = 5; column <= 13; column++) {
            assertNull(bare.get(column), "column " + column + " was not given");
        }
    }

    @Test
    @DisplayName("the trail is one table, so a step from any date is stored and nothing waits on a month being ready")
    void aStepFromAnyDateIsStored() {
        final Instant longAgo = Instant.parse("2020-01-15T12:00:00Z");
        repository.insert(List.of(new ItemEvent(longAgo, 3, SWORD, "core:sword", ItemAction.LOOT_SPAWN, null, null,
                "camp-1", "world", 0, 64, 0, null, "dungeon chest")));

        assertEquals("r", database.getDslContext()
                .fetchOne("SELECT relkind::text FROM pg_class WHERE relname = 'item_events'").get(0, String.class));
        assertEquals(longAgo, database.getDslContext()
                .fetchOne("SELECT occurred FROM item_events WHERE item_uuid = ?::uuid", SWORD.toString())
                .get(0, OffsetDateTime.class).toInstant());
    }

    @Test
    @DisplayName("a large batch is stored in several statements, all of it")
    void aLargeBatchIsStoredWhole() {
        final List<ItemEvent> events = new ArrayList<>();
        for (int i = 0; i < 2500; i++) {
            events.add(event(UUID.randomUUID(), ItemAction.LOGIN, 0, ALICE, null, null, null));
        }

        repository.insert(events);

        assertEquals(2500, database.getDslContext().fetchCount(database.getDslContext().selectFrom("item_events")));
    }

    private static List<String> actions(List<CachedLog> logs) {
        return logs.stream().map(CachedLog::getAction).toList();
    }

    /** A step {@code secondsAgo} seconds before now, at (world, 1, 64, -2) on camp-1. */
    private static ItemEvent event(UUID item, ItemAction action, int secondsAgo, UUID player, UUID other,
                                   String container, String detail) {
        return new ItemEvent(NOW.minusSeconds(secondsAgo), REALM, item, item.equals(AXE) ? "core:axe" : "core:sword",
                action, player, other, "camp-1", "world", 1, 64, -2, container, detail);
    }
}
