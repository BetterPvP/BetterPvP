package me.mykindos.betterpvp.core.logging.item;

import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.jooq.Record;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@DisplayName("Storing steps in item_events")
class ItemEventRepositoryTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    private static final UUID SWORD = UUID.fromString("5f0c9a2e-1111-4d6e-9a3b-aaaaaaaaaaaa");
    private static final UUID ALICE = UUID.fromString("0a11ce00-0000-4000-8000-000000000001");
    private static final UUID BOB = UUID.fromString("0b0b0000-0000-4000-8000-000000000002");

    private Database database;
    private ItemEventRepository repository;

    @BeforeEach
    void setUp() {
        database = TestPostgres.create(null, "item_events");
        repository = new ItemEventRepository(database);
    }

    @AfterEach
    void tearDown() {
        TestPostgres.close(database);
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
            events.add(new ItemEvent(NOW, 3, UUID.randomUUID(), "core:sword", ItemAction.LOGIN, ALICE, null, "camp-1",
                    "world", 1, 64, -2, null, null));
        }

        repository.insert(events);

        assertEquals(2500, database.getDslContext().fetchCount(database.getDslContext().selectFrom("item_events")));
    }
}
