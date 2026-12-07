package me.mykindos.betterpvp.clans.clans.repository;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The clan history in core's logs is copied into clan_events once, however often the copy runs. */
class ClanEventBackfillTest {

    private static final String BACKFILL = "clans-migrations/postgres/V20261207_2__Copy_clan_logs_to_clan_events.sql";

    private PluginHarness<Clans, ClansComponent> harness;
    private Database database;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        database = harness.getDatabase();
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void clanLogsAreCopiedOnceWithTheirPlayersAndMessage() throws IOException {
        final UUID steve = harness.join("Steve").getUniqueId();
        final UUID alex = harness.join("Alex").getUniqueId();
        final UUID forgotten = UUID.randomUUID();
        log(9001, "CLAN_CREATE", "Steve created Wolves", 1_700_000_000_000L,
                Map.of("Clan", "1", "ClanName", "Wolves", "Client", steve.toString()));
        log(9002, "CLAN_KICK", "Steve kicked Alex from Wolves", 1_700_000_001_000L,
                Map.of("Clan", "1", "ClanName", "Wolves", "Client", steve.toString(), "TargetClient", alex.toString()));
        log(9003, "CLAN_ALLIANCE_REQUEST", "Steve of Wolves asked Bears for an alliance", 1_700_000_002_000L,
                Map.of("Clan", "1", "ClanName", "Wolves", "Client", steve.toString(), "TargetClan", "2",
                        "TargetClanName", "Bears"));
        log(9004, "CLAN_JOIN", "Someone joined Wolves", 1_700_000_003_000L,
                Map.of("Clan", "1", "ClanName", "Wolves", "Client", forgotten.toString()));
        // A clan from before clan ids were numbers, and a log that isn't about a clan, stay behind
        log(9005, "CLAN_JOIN", "Steve joined Ghosts", 1_700_000_004_000L,
                Map.of("Clan", UUID.randomUUID().toString(), "Client", steve.toString()));
        log(9006, "SHOP_BUY", "Steve bought bread", 1_700_000_005_000L,
                Map.of("Clan", "1", "Client", steve.toString()));

        backfill();
        backfill();

        final List<ClanEventRows.Row> events = ClanEventRows.of(database, 1);
        assertEquals(List.of("CREATE", "KICK", "ALLIANCE_REQUEST", "JOIN"),
                events.stream().map(ClanEventRows.Row::type).toList());
        assertEquals(4, count("SELECT COUNT(*) FROM clan_events"));
        assertEquals(1_700_000_001_000L, count("SELECT (EXTRACT(EPOCH FROM occurred) * 1000)::BIGINT FROM clan_events"
                + " WHERE id = 9002"));

        final ClanEventRows.Row created = events.getFirst();
        assertEquals(steve, created.actor());
        assertEquals("Wolves", created.clanName());
        assertEquals("Steve created Wolves", created.message());

        final ClanEventRows.Row kicked = events.get(1);
        assertEquals(steve, kicked.actor());
        assertEquals(alex, kicked.target());

        final ClanEventRows.Row requested = events.get(2);
        assertEquals(2L, requested.targetClan());
        assertEquals("Bears", requested.targetClanName());

        // A player no longer in clients is left out, and the message still names them
        assertNull(events.get(3).actor());
        assertEquals("Someone joined Wolves", events.get(3).message());
    }

    private void log(long id, String action, String message, long time, Map<String, String> context) {
        database.getDslContext().execute("INSERT INTO logs (id, realm, level, action, message, log_time)"
                + " VALUES (?, 1, 'INFO', ?, ?, ?)", id, action, message, time);
        context.forEach((key, value) -> database.getDslContext().execute(
                "INSERT INTO logs_context (log_id, realm, context, value) VALUES (?, 1, ?, ?)", id, key, value));
    }

    /** Runs the migration's SQL again, as Flyway ran it when the plugin started. */
    private void backfill() throws IOException {
        final String sql;
        try (InputStream in = Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream(BACKFILL))) {
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        database.getDslContext().connection(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
        });
    }

    private long count(String sql) {
        return Objects.requireNonNull(database.getDslContext().fetchValue(sql), sql) instanceof Number number
                ? number.longValue()
                : -1;
    }
}
