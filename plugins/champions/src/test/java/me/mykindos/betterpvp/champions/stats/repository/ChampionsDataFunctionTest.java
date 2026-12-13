package me.mykindos.betterpvp.champions.stats.repository;

import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * get_champions_data gives, class by class, what the function it replaced gave on the same kills, except that
 * assists from another realm no longer count.
 */
class ChampionsDataFunctionTest {

    /** The fixture's first client id, clear of the clients core's migrations add. */
    private static final long FIRST = 101;
    private static final int CLIENTS = 10;
    private static final int[] REALMS = {1, 2};
    private static final List<String> CLASSES = List.of("", "ASSASSIN", "KNIGHT", "MAGE", "RANGER");

    private static Database database;
    private static DSLContext sql;
    /** "client/realm/class" -> assists in that realm, and "client/class" -> assists in every realm. */
    private static final Map<String, Integer> ASSISTS_BY_REALM = new HashMap<>();
    private static final Map<String, Integer> ASSISTS_EVERYWHERE = new HashMap<>();

    @BeforeAll
    static void seed() {
        database = TestPostgres.create("classpath:champions-migrations/postgres/", "champions");
        sql = database.getDslContext();
        sql.execute(previous("champions-migrations/postgres/V20251024_1__Move_server_season_to_int.sql", "get_champions_data"));

        final Random random = new Random(309);
        for (long id = FIRST; id < FIRST + CLIENTS; id++) {
            sql.execute("INSERT INTO clients (id, uuid, name) VALUES (?, ?, ?)", id, uuid(id), "Player" + id);
            for (int realm : REALMS) {
                for (String role : CLASSES) {
                    if (random.nextInt(3) == 0) {
                        continue;
                    }
                    sql.execute("INSERT INTO champions_combat_stats (client, realm, class, rating, killstreak, highest_killstreak, valid)"
                            + " VALUES (?, ?, ?, ?, ?, ?, ?)", id, realm, role, 1_400 + random.nextInt(300), random.nextInt(5),
                            5 + random.nextInt(5), random.nextInt(6) != 0);
                }
            }
        }

        long contributionId = 1;
        for (long killId = 1; killId <= 300; killId++) {
            final int realm = REALMS[random.nextInt(REALMS.length)];
            final long killer = FIRST + random.nextInt(CLIENTS);
            final long victim = other(random, killer);
            sql.execute("INSERT INTO kills (id, realm, killer, victim, contribution, damage, rating_delta, time, valid)"
                    + " VALUES (?, ?, ?, ?, 1, 10, 15, 0, ?)", killId, realm, killer, victim, random.nextInt(8) != 0);
            // Some kills were never given classes, and count for no class
            if (random.nextInt(10) != 0) {
                sql.execute("INSERT INTO champions_kills (kill_id, killer_class, victim_class) VALUES (?, ?, ?)",
                        killId, role(random), role(random));
            }
            final Set<Long> helpers = new HashSet<>();
            for (int i = random.nextInt(3); i > 0; i--) {
                final long helper = other(random, killer);
                if (!helpers.add(helper)) {
                    continue;
                }
                final long id = contributionId++;
                sql.execute("INSERT INTO kill_contributions (id, kill_id, contributor, contribution, damage)"
                        + " VALUES (?, ?, ?, 0.3, 3)", id, killId, helper);
                final String role = role(random);
                sql.execute("INSERT INTO champions_kill_contributions (contribution_id, contributor_class) VALUES (?, ?)", id, role);
                ASSISTS_BY_REALM.merge(helper + "/" + realm + "/" + role, 1, Integer::sum);
                ASSISTS_EVERYWHERE.merge(helper + "/" + role, 1, Integer::sum);
            }
        }
    }

    @AfterAll
    static void close() {
        TestPostgres.close(database);
    }

    @Test
    @DisplayName("Each class's kills, deaths, rating and killstreaks are what the previous function read")
    void sameNumbersAsThePreviousFunction() {
        int rows = 0;
        for (long id = FIRST - 1; id < FIRST + CLIENTS; id++) {
            for (int realm : new int[]{1, 2, 3}) {
                final Result<Record> previous = read("previous_get_champions_data", id, realm);
                final Result<Record> current = read("get_champions_data", id, realm);
                assertEquals(previous.getValues("class"), current.getValues("class"), "classes of client " + id + " in realm " + realm);
                for (int i = 0; i < previous.size(); i++) {
                    for (String column : List.of("kills", "deaths", "rating", "killstreak", "highest_killstreak")) {
                        assertEquals(previous.get(i).get(column), current.get(i).get(column),
                                column + " of client " + id + " as " + previous.get(i).get("class") + " in realm " + realm);
                    }
                    rows++;
                }
            }
        }
        assertTrue(rows > 50, "the fixture reads back a class for most players");
    }

    @Test
    @DisplayName("Each class's assists count only the realm's kills, where the previous function counted every realm's")
    void assistsCountOnlyThisRealm() {
        boolean anotherRealmCounted = false;
        for (long id = FIRST; id < FIRST + CLIENTS; id++) {
            for (int realm : REALMS) {
                final Result<Record> previous = read("previous_get_champions_data", id, realm);
                final Result<Record> current = read("get_champions_data", id, realm);
                for (int i = 0; i < current.size(); i++) {
                    final String role = current.get(i).get("class", String.class);
                    final long expected = ASSISTS_BY_REALM.getOrDefault(id + "/" + realm + "/" + role, 0);
                    final long everywhere = ASSISTS_EVERYWHERE.getOrDefault(id + "/" + role, 0);

                    assertEquals(expected, current.get(i).get("assists", Long.class), "assists of client " + id + " as " + role);
                    assertEquals(everywhere, previous.get(i).get("assists", Long.class), "the previous function counted every realm");
                    anotherRealmCounted |= expected != everywhere;
                }
            }
        }
        assertTrue(anotherRealmCounted, "the fixture has assists in both realms");
    }

    private static Result<Record> read(String function, long client, int realm) {
        return sql.fetch("SELECT * FROM " + function + "(?, ?) ORDER BY class", uuid(client), realm);
    }

    private static String role(Random random) {
        return CLASSES.get(random.nextInt(CLASSES.size()));
    }

    private static long other(Random random, long not) {
        long id;
        do {
            id = FIRST + random.nextInt(CLIENTS);
        } while (id == not);
        return id;
    }

    /** Client FIRST - 1 doesn't exist. */
    private static String uuid(long id) {
        return String.format("00000000-0000-0000-0000-%012d", id);
    }

    /** The function as a shipped migration defined it, renamed so it sits beside the current one. */
    private static String previous(String migration, String function) {
        try (InputStream in = ChampionsDataFunctionTest.class.getClassLoader().getResourceAsStream(migration)) {
            final String text = new String(Objects.requireNonNull(in, migration).readAllBytes(), StandardCharsets.UTF_8);
            final int start = text.indexOf("CREATE OR REPLACE FUNCTION " + function + "(");
            final int end = text.indexOf("$$;", text.indexOf("AS $$", start) + "AS $$".length());
            return text.substring(start, end + 3).replace("FUNCTION " + function + "(", "FUNCTION previous_" + function + "(");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
