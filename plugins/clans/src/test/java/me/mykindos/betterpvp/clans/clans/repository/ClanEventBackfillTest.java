package me.mykindos.betterpvp.clans.clans.repository;

import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The clan history in core's logs is copied into clan_events once, however often the copy runs, and the logs are
 * dropped only after that copy, whichever of core and Clans gets to its drop first.
 */
class ClanEventBackfillTest {

    private static final String MIGRATIONS = "classpath:clans-migrations/postgres/";
    private static final String BACKFILL = "clans-migrations/postgres/V20261207_2__Copy_clan_logs_to_clan_events.sql";
    /** Core's last migration before it drops the logs. */
    private static final String CORE_WITH_LOGS = "20261208.312.4";
    /** Clans' last migration before clan_events. */
    private static final String CLANS_WITHOUT_EVENTS = "20261205.310";
    private static final String CLANS_COPIED = "20261207.2";

    private static final UUID STEVE = UUID.fromString("00000000-0000-0000-0000-00000000005e");
    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-0000000000a1");

    private DataSource source;
    private DSLContext ctx;

    @BeforeEach
    void setUp() {
        source = TestPostgres.coreUpTo(CORE_WITH_LOGS);
        ctx = DSL.using(source, SQLDialect.POSTGRES);
        ctx.execute("INSERT INTO clients (id, uuid, name) VALUES (101, ?, 'Steve'), (102, ?, 'Alex')",
                STEVE.toString(), ALEX.toString());
    }

    @AfterEach
    void tearDown() throws Exception {
        if (source instanceof AutoCloseable pool) {
            pool.close();
        }
    }

    @Test
    @DisplayName("core leaves the logs to Clans until Clans has copied its history, and Clans drops them after")
    void clanLogsAreCopiedOnceThenDropped() throws IOException {
        TestPostgres.migrate(source, MIGRATIONS, "clans", CLANS_WITHOUT_EVENTS);
        writeClanLogs();

        TestPostgres.migrateCore(source);
        assertTrue(logsRemain(), "core dropped the logs before Clans copied them");

        TestPostgres.migrate(source, MIGRATIONS, "clans", CLANS_COPIED);
        backfill();
        TestPostgres.migrate(source, MIGRATIONS, "clans", null);

        final List<ClanEventRows.Row> events = ClanEventRows.of(ctx, 1);
        assertEquals(List.of("CREATE", "KICK", "ALLIANCE_REQUEST", "JOIN"),
                events.stream().map(ClanEventRows.Row::getType).toList());
        assertEquals(4, count("SELECT COUNT(*) FROM clan_events"));
        assertEquals(1_700_000_001_000L, count("SELECT (EXTRACT(EPOCH FROM occurred) * 1000)::BIGINT FROM clan_events"
                + " WHERE id = 9002"));

        final ClanEventRows.Row created = events.getFirst();
        assertEquals(STEVE, created.getActor());
        assertEquals("Wolves", created.getClanName());
        assertEquals("Steve created Wolves", created.getMessage());

        final ClanEventRows.Row kicked = events.get(1);
        assertEquals(STEVE, kicked.getActor());
        assertEquals(ALEX, kicked.getTarget());

        final ClanEventRows.Row requested = events.get(2);
        assertEquals(2L, requested.getTargetClan());
        assertEquals("Bears", requested.getTargetClanName());

        // A player no longer in clients is left out, and the message still names them
        assertNull(events.get(3).getActor());
        assertEquals("Someone joined Wolves", events.get(3).getMessage());

        assertLogsGone();
    }

    @Test
    @DisplayName("once Clans has copied its history, core drops the logs itself and Clans finds nothing left")
    void coreDropsTheLogsOnceClansHasCopiedThem() {
        TestPostgres.migrate(source, MIGRATIONS, "clans", CLANS_WITHOUT_EVENTS);
        writeClanLogs();
        TestPostgres.migrate(source, MIGRATIONS, "clans", CLANS_COPIED);

        TestPostgres.migrateCore(source);
        assertLogsGone();

        TestPostgres.migrate(source, MIGRATIONS, "clans", null);
        assertEquals(4, ClanEventRows.of(ctx, 1).size());
        assertLogsGone();
    }

    @Test
    @DisplayName("on a new database core drops the logs before Clans exists, and Clans has nothing to copy")
    void aNewDatabaseHasNoLogs() {
        TestPostgres.migrateCore(source);
        assertLogsGone();

        TestPostgres.migrate(source, MIGRATIONS, "clans", null);
        assertEquals(0, count("SELECT COUNT(*) FROM clan_events"));
        assertLogsGone();
    }

    private void writeClanLogs() {
        final UUID forgotten = UUID.randomUUID();
        log(9001, "CLAN_CREATE", "Steve created Wolves", 1_700_000_000_000L,
                Map.of("Clan", "1", "ClanName", "Wolves", "Client", STEVE.toString()));
        log(9002, "CLAN_KICK", "Steve kicked Alex from Wolves", 1_700_000_001_000L,
                Map.of("Clan", "1", "ClanName", "Wolves", "Client", STEVE.toString(), "TargetClient", ALEX.toString()));
        log(9003, "CLAN_ALLIANCE_REQUEST", "Steve of Wolves asked Bears for an alliance", 1_700_000_002_000L,
                Map.of("Clan", "1", "ClanName", "Wolves", "Client", STEVE.toString(), "TargetClan", "2",
                        "TargetClanName", "Bears"));
        log(9004, "CLAN_JOIN", "Someone joined Wolves", 1_700_000_003_000L,
                Map.of("Clan", "1", "ClanName", "Wolves", "Client", forgotten.toString()));
        // A clan from before clan ids were numbers, and a log that isn't about a clan, stay behind
        log(9005, "CLAN_JOIN", "Steve joined Ghosts", 1_700_000_004_000L,
                Map.of("Clan", UUID.randomUUID().toString(), "Client", STEVE.toString()));
        log(9006, "SHOP_BUY", "Steve bought bread", 1_700_000_005_000L,
                Map.of("Clan", "1", "Client", STEVE.toString()));
    }

    private void log(long id, String action, String message, long time, Map<String, String> context) {
        ctx.execute("INSERT INTO logs (id, realm, level, action, message, log_time) VALUES (?, 1, 'INFO', ?, ?, ?)",
                id, action, message, time);
        context.forEach((key, value) -> ctx.execute(
                "INSERT INTO logs_context (log_id, realm, context, value) VALUES (?, 1, ?, ?)", id, key, value));
    }

    /** Runs the copy's SQL again, as a second run of it would. */
    private void backfill() throws IOException {
        final String sql;
        try (InputStream in = Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream(BACKFILL))) {
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        ctx.connection(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
        });
    }

    private boolean logsRemain() {
        return exists("logs") && exists("logs_context");
    }

    private void assertLogsGone() {
        assertFalse(exists("logs"), "logs is still there");
        assertFalse(exists("logs_context"), "logs_context is still there");
        assertEquals(0, count("SELECT COUNT(*) FROM pg_proc WHERE proname IN"
                + " ('get_log_messages_by_context_and_value', 'get_log_messages_by_context_and_action')"));
    }

    private boolean exists(String table) {
        return ctx.fetchValue(DSL.field("to_regclass({0}) IS NOT NULL", Boolean.class, DSL.val(table)));
    }

    private long count(String sql) {
        return Objects.requireNonNull(ctx.fetchValue(sql), sql) instanceof Number number ? number.longValue() : -1;
    }
}
