package me.mykindos.betterpvp.progression.database;

import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** CLANS-324 sums every raw catch and log into its player's UTC day, and forwards what old servers still write. */
class DailyTotalsBackfillTest {

    private static final String MIGRATIONS = "classpath:progression-migrations/postgres/";
    /** Every 997 seconds over about 11 days, so catches fall either side of several midnights. */
    private static final long START = Instant.parse("2026-05-15T22:00:00Z").toEpochMilli();

    private DataSource source;
    private DSLContext ctx;

    @BeforeEach
    void setUp() {
        source = TestPostgres.coreUpTo(null);
        TestPostgres.migrate(source, MIGRATIONS, "progression", "20261210.320");
        ctx = DSL.using(source, SQLDialect.POSTGRES);
        ctx.execute("INSERT INTO clients (id, uuid, name) VALUES (101, 'backfill-1', 'One'), (102, 'backfill-2', 'Two')");
        for (int season = 1; season <= 2; season++) {
            ctx.execute("CREATE TABLE progression_fishing_season_" + season + " PARTITION OF progression_fishing FOR VALUES IN (" + season + ")");
            ctx.execute("CREATE TABLE progression_woodcutting_season_" + season + " PARTITION OF progression_woodcutting FOR VALUES IN (" + season + ")");
        }
        // Weights repeat every 20 catches, so some days have two biggest fish of different types
        ctx.execute("""
                INSERT INTO progression_fishing (client, season, type, weight, timestamp)
                SELECT 101 + g % 2, 1 + (g / 7) % 2, (ARRAY['Trout', 'Salmon', 'Cod'])[1 + g % 3], 1 + (g * 37) % 20, ? + g * 997000
                FROM generate_series(0, 999) AS g""", START);
        ctx.execute("""
                INSERT INTO progression_woodcutting (client, season, material, location, amount, timestamp)
                SELECT 101 + g % 2, 1 + (g / 7) % 2, 'OAK_LOG', 'world,0,0,0', CASE WHEN g % 50 = 0 THEN NULL ELSE 1 + g % 4 END, ? + g * 997000
                FROM generate_series(0, 999) AS g""", START);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (source instanceof AutoCloseable pool) {
            pool.close();
        }
    }

    @Test
    @DisplayName("Totals per player and season, and each day's biggest fish, match the raw rows")
    void theBackfillMatchesTheRawRows() {
        final String utcDay = "(to_timestamp(timestamp / 1000.0) AT TIME ZONE 'UTC')::date";
        final Result<Record> fishBySeason = ctx.fetch("SELECT client, season, COUNT(*)::bigint AS n, SUM(weight)::bigint AS w "
                + "FROM progression_fishing GROUP BY 1, 2 ORDER BY 1, 2");
        final Map<String, Integer> biggestByDay = new HashMap<>();
        final Map<String, Set<String>> biggestTypesByDay = new HashMap<>();
        ctx.fetch("SELECT client, season, day, weight, type FROM (SELECT client, season, " + utcDay + " AS day, weight, type, "
                        + "MAX(weight) OVER (PARTITION BY client, season, " + utcDay + ") AS biggest FROM progression_fishing) f "
                        + "WHERE weight = biggest")
                .forEach(row -> {
                    final String key = row.get("client") + "/" + row.get("season") + "/" + row.get("day");
                    biggestByDay.put(key, row.get("weight", Integer.class));
                    biggestTypesByDay.computeIfAbsent(key, k -> new HashSet<>()).add(row.get("type", String.class));
                });
        final Result<Record> logsBySeason = ctx.fetch("SELECT client, season, COALESCE(SUM(amount), 0)::bigint AS logs "
                + "FROM progression_woodcutting GROUP BY 1, 2 ORDER BY 1, 2");
        final Result<Record> logsByDay = ctx.fetch("SELECT client, season, " + utcDay + " AS day, COALESCE(SUM(amount), 0)::bigint AS logs "
                + "FROM progression_woodcutting GROUP BY 1, 2, 3 ORDER BY 1, 2, 3");
        assertTrue(biggestTypesByDay.values().stream().anyMatch(types -> types.size() > 1), "the data has a tie to settle");

        TestPostgres.migrate(source, MIGRATIONS, "progression", null);

        assertEquals(fishBySeason.intoMaps(), ctx.fetch("SELECT client, season, SUM(fish_count)::bigint AS n, SUM(total_weight)::bigint AS w "
                + "FROM progression_fishing_daily GROUP BY 1, 2 ORDER BY 1, 2").intoMaps());
        final Result<Record> days = ctx.fetch("SELECT client, season, day, biggest_weight, biggest_type FROM progression_fishing_daily");
        assertEquals(biggestByDay.size(), days.size());
        for (Record day : days) {
            final String key = day.get("client") + "/" + day.get("season") + "/" + day.get("day");
            assertEquals(biggestByDay.get(key), day.get("biggest_weight", Integer.class), key);
            assertTrue(biggestTypesByDay.get(key).contains(day.get("biggest_type", String.class)), key);
        }

        assertEquals(logsBySeason.intoMaps(), ctx.fetch("SELECT client, season, SUM(logs)::bigint AS logs "
                + "FROM progression_woodcutting_daily GROUP BY 1, 2 ORDER BY 1, 2").intoMaps());
        assertEquals(logsByDay.intoMaps(), ctx.fetch("SELECT client, season, day, logs FROM progression_woodcutting_daily "
                + "ORDER BY 1, 2, 3").intoMaps());

        assertEquals(0, ctx.fetchCount(DSL.table("progression_fishing")));
        assertEquals(0, ctx.fetchCount(DSL.table("progression_woodcutting")));
        for (String function : List.of("get_top_fishing_by_weight", "get_top_fishing_by_count", "get_client_fishing_weight",
                "get_client_fishing_count", "get_biggest_fish_caught", "get_biggest_fish_caught_by_client")) {
            assertFalse(ctx.fetchExists(DSL.selectOne().from("pg_proc").where("proname = ?", function)), function);
        }
    }

    @Test
    @DisplayName("A catch or log an old server writes goes to its day instead of the raw table")
    void oldServersWritesAreForwarded() {
        TestPostgres.migrate(source, MIGRATIONS, "progression", null);
        final long midnight = Instant.parse("2026-12-06T00:00:00Z").toEpochMilli();

        ctx.execute("INSERT INTO progression_fishing (client, season, type, weight, timestamp) VALUES (101, 1, 'Cod', 5, ?)", midnight - 1);
        ctx.execute("INSERT INTO progression_fishing (client, season, type, weight, timestamp) VALUES (101, 1, 'Pike', 8, ?)", midnight);
        ctx.execute("INSERT INTO progression_fishing (client, season, type, weight, timestamp) VALUES (101, 1, 'Carp', 6, ?)", midnight + 1);
        ctx.execute("INSERT INTO progression_woodcutting (client, season, material, location, amount, timestamp) VALUES (102, 2, 'OAK_LOG', '', 3, ?)", midnight);
        ctx.execute("INSERT INTO progression_woodcutting (client, season, material, location, amount, timestamp) VALUES (102, 2, 'OAK_LOG', '', 4, ?)", midnight + 5);

        assertEquals(0, ctx.fetchCount(DSL.table("progression_fishing")));
        assertEquals(0, ctx.fetchCount(DSL.table("progression_woodcutting")));
        assertEquals(List.of("2026-12-05 1 5 Cod", "2026-12-06 2 14 Pike"), ctx.fetch("SELECT day, fish_count, total_weight, biggest_type "
                        + "FROM progression_fishing_daily WHERE client = 101 AND season = 1 AND day >= DATE '2026-12-05' ORDER BY day")
                .stream().map(row -> row.get(0) + " " + row.get(1) + " " + row.get(2) + " " + row.get(3)).collect(Collectors.toList()));
        assertEquals(7L, ctx.fetchValue("SELECT logs FROM progression_woodcutting_daily WHERE client = 102 AND season = 2 AND day = DATE '2026-12-06'"));
    }
}
