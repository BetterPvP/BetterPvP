package me.mykindos.betterpvp.core.client.achievements.repository;

import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The CLANS-321 migrations on a database holding the duplicate completions production has: the dedup keeps the
 * earliest of each, and the unique index can then be built.
 */
class AchievementCompletionDedupTest {

    private static final String MIGRATIONS = "core-migrations/postgres/achievements/";
    private static final LocalDateTime START = LocalDateTime.of(2026, 6, 1, 12, 0);

    private static Database database;

    @BeforeAll
    static void start() {
        database = TestPostgres.create(null, "achievement_dedup");
        database.getDslContext().execute("INSERT INTO seasons (id, start, name) VALUES (1, '2026-01-01', 'One') ON CONFLICT DO NOTHING");
        database.getDslContext().execute("INSERT INTO realms (id, server, season) VALUES (1, 0, 1) ON CONFLICT DO NOTHING");
        // A completion's client must exist since CLANS-320
        database.getDslContext().execute("INSERT INTO clients (id, uuid, name) VALUES (1, 'dedup-1', 'One'), (2, 'dedup-2', 'Two') "
                + "ON CONFLICT DO NOTHING");
        // Back to the schema before the index, so duplicates can be written as they were
        database.getDslContext().execute("DROP INDEX uq_achievement_completions_completion");
    }

    @AfterAll
    static void stop() {
        TestPostgres.close(database);
    }

    @Test
    @DisplayName("The dedup keeps the earliest of each completion and its period, and the unique index then builds")
    void duplicatesAreRemovedKeepingTheEarliest() throws IOException {
        // One player saved the same season completion many times in one second, as the demolisher ones were
        for (long id = 100; id < 110; id++) {
            complete(id, 1, "demolisher_50", 0, 1, null);
        }
        // An earlier one with a higher id is still the one kept
        complete(99_999, 1, "demolisher_50", -1, 1, null);
        // The same achievement in a realm, and with no period, are completions of their own
        complete(200, 1, "demolisher_50", 0, null, 1);
        complete(201, 1, "demolisher_50", 1, null, 1);
        complete(300, 1, "upkeeper_10", 5, null, null);
        complete(301, 1, "upkeeper_10", 5, null, null);
        complete(302, 2, "upkeeper_10", 6, null, null);

        database.getDslContext().transaction(config -> config.dsl().execute(migration("V20261206_321__Deduplicate_achievement_completions.sql")));

        assertEquals(List.of(200L, 300L, 302L, 99_999L), longs("SELECT id FROM achievement_completions ORDER BY id"));
        assertEquals(List.of(99_999L), longs("SELECT id FROM achievement_completions WHERE season = 1"));
        assertEquals(List.of(200L), longs("SELECT id FROM achievement_completions WHERE realm = 1"));

        database.getDslContext().execute(migration("V20261206_321_2__Unique_achievement_completion.sql"));
        assertEquals(1, database.getDslContext().fetchValues("SELECT 1 FROM pg_index i JOIN pg_class c ON c.oid = i.indexrelid "
                + "WHERE c.relname = 'uq_achievement_completions_completion' AND i.indisunique AND i.indisvalid").size());
    }

    private static void complete(long id, long client, String key, int minutes, Integer season, Integer realm) {
        database.getDslContext().execute("INSERT INTO achievement_completions (id, client, namespace, keyname, timestamp, "
                + "season, realm) VALUES (?, ?, 'clans', ?, ?, ?, ?)", id, client, key, START.plusMinutes(minutes), season, realm);
    }

    private static List<Long> longs(String sql) {
        return database.getDslContext().fetchValues(sql).stream().map(value -> ((Number) value).longValue()).toList();
    }

    private static String migration(String name) throws IOException {
        try (InputStream in = AchievementCompletionDedupTest.class.getClassLoader().getResourceAsStream(MIGRATIONS + name)) {
            if (in == null) {
                throw new IOException("No migration " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
