package me.mykindos.betterpvp.core.client.achievements.repository;

import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.jooq.Tables;
import me.mykindos.betterpvp.core.database.jooq.tables.records.GetClientAchievementRanksRecord;
import me.mykindos.betterpvp.core.database.jooq.tables.records.GetTotalAchievementCompletionsRecord;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.jooq.Record;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The ranks and totals the achievement functions work out, on completions written straight into the database:
 * a rank counts the other players who completed the achievement earlier in the same season or realm, each player
 * once however many times their completion was saved (CLANS-314).
 */
class AchievementRanksTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 1, 1, 0, 0);
    private static final AtomicLong IDS = new AtomicLong(1);

    private static Database database;

    @BeforeAll
    static void start() {
        database = TestPostgres.create(null, "achievement_ranks");
        database.getDslContext().execute("INSERT INTO seasons (id, start, name) VALUES (1, '2026-01-01', 'One'), "
                + "(2, '2026-06-01', 'Two') ON CONFLICT DO NOTHING");
        database.getDslContext().execute("INSERT INTO realms (id, server, season) VALUES (1, 0, 1) ON CONFLICT DO NOTHING");
    }

    @AfterAll
    static void stop() {
        TestPostgres.close(database);
    }

    @Test
    @DisplayName("A rank counts earlier players in the same season only, each once however often they were saved")
    void seasonRanksAreScopedAndCountPlayersOnce() {
        final String key = "season_scoped";
        complete(1, key, 0, 1, null);
        complete(1, key, 0, 1, null);
        complete(1, key, 0, 1, null);
        complete(2, key, 1, 1, null);
        // Earlier, but in another season or with no season at all, so neither counts towards season 1
        complete(3, key, -5, 2, null);
        complete(4, key, -5, null, null);
        complete(5, key, 2, 1, null);

        assertEquals(0, rank(1, key));
        assertEquals(1, rank(2, key));
        assertEquals(0, rank(3, key));
        assertEquals(0, rank(4, key));
        assertEquals(2, rank(5, key));
        // Player 1's three saves are one completion, ranked once
        assertEquals(1, Tables.GET_CLIENT_ACHIEVEMENT_RANKS(database.getDslContext().configuration(), 1L).stream()
                .filter(r -> key.equals(r.getKeyname())).count());
    }

    @Test
    @DisplayName("A realm rank counts earlier players in that realm, and players who finish together share a rank")
    void realmRanksAreScoped() {
        final String key = "realm_scoped";
        complete(11, key, -10, null, null);
        complete(12, key, 0, null, 1);
        complete(13, key, 0, null, 1);
        complete(14, key, 3, null, 1);

        assertEquals(0, rank(12, key));
        assertEquals(0, rank(13, key));
        assertEquals(2, rank(14, key));
        assertEquals(0, rank(11, key));
    }

    @Test
    @DisplayName("Totals count each player once per season or realm")
    void totalsCountPlayersOncePerScope() {
        final String key = "totals";
        complete(21, key, 0, 1, null);
        complete(21, key, 0, 1, null);
        complete(22, key, 1, 1, null);
        complete(23, key, 1, 2, null);
        complete(24, key, 1, null, null);

        final Map<String, Long> totals = Tables.GET_TOTAL_ACHIEVEMENT_COMPLETIONS(database.getDslContext().configuration())
                .stream()
                .filter(r -> key.equals(r.getKeyname()))
                .collect(Collectors.toMap(AchievementRanksTest::scope, GetTotalAchievementCompletionsRecord::getTotal));
        assertEquals(Map.of("season 1", 2L, "season 2", 1L, "none", 1L), totals);
    }

    @Test
    @DisplayName("A completion a server on the old code saves to the season or realm table gets its period copied over")
    void oldSideTablesAreCopiedOntoTheCompletion() {
        final long seasonal = complete(31, "copied", 0, null, null);
        database.getDslContext().execute("INSERT INTO achievement_completions_season (id, season) VALUES (?, 2)", seasonal);
        final long realmed = complete(32, "copied", 0, null, null);
        database.getDslContext().execute("INSERT INTO achievement_completions_realm (id, realm) VALUES (?, 1)", realmed);

        final Record season = database.getDslContext().fetchOne(
                "SELECT season, realm FROM achievement_completions WHERE id = ?", seasonal);
        final Record realm = database.getDslContext().fetchOne(
                "SELECT season, realm FROM achievement_completions WHERE id = ?", realmed);
        assertEquals(2, ((Number) season.get("season")).intValue());
        assertEquals(1, ((Number) realm.get("realm")).intValue());
    }

    @Test
    @DisplayName("Each earlier-players count seeks the rank index instead of reading the whole table")
    void rankCountSeeksTheIndex() throws Exception {
        complete(41, "planned", 0, 1, null);
        final String plan = database.getDslContext().connectionResult(connection -> {
            try (Statement statement = connection.createStatement()) {
                // The test table is tiny, so a sequential scan would win on cost: switch it off to see what can be used
                statement.execute("SET enable_seqscan = off");
                final StringBuilder lines = new StringBuilder();
                try (ResultSet result = statement.executeQuery(
                        "EXPLAIN SELECT * FROM get_client_achievement_ranks(41)")) {
                    while (result.next()) {
                        lines.append(result.getString(1)).append('\n');
                    }
                }
                statement.execute("RESET enable_seqscan");
                return lines.toString();
            }
        });
        // STABLE lets the planner inline the function, so the plan shows the count's own scan
        assertTrue(plan.contains("idx_achievement_completions_rank"), plan);
    }

    private static int rank(long client, String key) {
        final GetClientAchievementRanksRecord record = Tables.GET_CLIENT_ACHIEVEMENT_RANKS(
                        database.getDslContext().configuration(), client).stream()
                .filter(r -> key.equals(r.getKeyname()))
                .findFirst()
                .orElseThrow();
        return Math.toIntExact(record.getRank());
    }

    private static String scope(GetTotalAchievementCompletionsRecord record) {
        if (record.getSeason() != null) {
            return "season " + record.getSeason();
        }
        return record.getRealm() != null ? "realm " + record.getRealm() : "none";
    }

    private static long complete(long client, String key, int minutes, Integer season, Integer realm) {
        final long id = IDS.getAndIncrement();
        database.getDslContext().execute("INSERT INTO achievement_completions (id, client, namespace, keyname, timestamp, "
                + "season, realm) VALUES (?, ?, 'test', ?, ?, ?, ?)", id, client, key, START.plusMinutes(minutes), season, realm);
        return id;
    }
}
