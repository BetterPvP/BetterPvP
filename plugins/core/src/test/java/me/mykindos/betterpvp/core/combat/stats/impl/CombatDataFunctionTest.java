package me.mykindos.betterpvp.core.combat.stats.impl;

import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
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
 * get_combat_data counts one player's rows instead of grouping the whole realm. On the same kills it gives what the
 * function it replaced gave, except that assists from another realm no longer count.
 */
class CombatDataFunctionTest {

    /** The fixture's first client id, clear of the clients core's migrations add. */
    private static final long FIRST = 101;
    private static final int CLIENTS = 12;
    private static final int[] REALMS = {1, 2};
    /** A client with no combat stats at all, whose counts read as zero. */
    private static final long NO_STATS = 112;

    private static Database database;
    private static DSLContext sql;
    /** realm -> contributor -> assists, and contributor -> assists in every realm. */
    private static final Map<Integer, Map<Long, Integer>> ASSISTS_BY_REALM = new HashMap<>();
    private static final Map<Long, Integer> ASSISTS_EVERYWHERE = new HashMap<>();
    private static final Set<String> INVALID_STATS = new HashSet<>();

    @BeforeAll
    static void seed() {
        database = TestPostgres.create(null, "combat_data_function");
        sql = database.getDslContext();
        sql.execute(previous("core-migrations/postgres/combat/V20260511_2__Fix_get_combat_data.sql", "get_combat_data"));

        final Random random = new Random(309);
        for (long id = FIRST; id < FIRST + CLIENTS; id++) {
            sql.execute("INSERT INTO clients (id, uuid, name) VALUES (?, ?, ?)", id, uuid(id), "Player" + id);
            for (int realm : REALMS) {
                if (id == NO_STATS) {
                    continue;
                }
                final boolean valid = random.nextInt(6) != 0;
                if (!valid) {
                    INVALID_STATS.add(id + "/" + realm);
                }
                sql.execute("INSERT INTO combat_stats (client, realm, rating, killstreak, highest_killstreak, valid)"
                        + " VALUES (?, ?, ?, ?, ?, ?)", id, realm, 1_400 + random.nextInt(300), random.nextInt(5),
                        5 + random.nextInt(5), valid);
            }
        }

        long contributionId = 1;
        for (long killId = 1; killId <= 300; killId++) {
            final int realm = REALMS[random.nextInt(REALMS.length)];
            final long killer = FIRST + random.nextInt(CLIENTS);
            final long victim = other(random, killer);
            sql.execute("INSERT INTO kills (id, realm, killer, victim, contribution, damage, rating_delta, time, valid)"
                    + " VALUES (?, ?, ?, ?, 1, 10, 15, 0, ?)", killId, realm, killer, victim, random.nextInt(8) != 0);
            final Set<Long> helpers = new HashSet<>();
            for (int i = random.nextInt(3); i > 0; i--) {
                final long helper = other(random, killer);
                if (helpers.add(helper)) {
                    sql.execute("INSERT INTO kill_contributions (id, kill_id, contributor, contribution, damage)"
                            + " VALUES (?, ?, ?, 0.3, 3)", contributionId++, killId, helper);
                    ASSISTS_BY_REALM.computeIfAbsent(realm, r -> new HashMap<>()).merge(helper, 1, Integer::sum);
                    ASSISTS_EVERYWHERE.merge(helper, 1, Integer::sum);
                }
            }
        }
    }

    @AfterAll
    static void close() {
        TestPostgres.close(database);
    }

    @Test
    @DisplayName("Kills, deaths, rating and killstreaks are what the previous function read, for every player and realm")
    void sameNumbersAsThePreviousFunction() {
        final List<String> checked = new ArrayList<>();
        for (String player : players()) {
            for (int realm : new int[]{1, 2, 3}) {
                final Record previous = sql.fetchOne("SELECT * FROM previous_get_combat_data(?, ?)", player, realm);
                final Record current = sql.fetchOne("SELECT * FROM get_combat_data(?, ?)", player, realm);
                final String where = player + " in realm " + realm;
                for (String column : List.of("kills", "deaths", "rating", "killstreak", "highest_killstreak")) {
                    assertEquals(Objects.requireNonNull(previous).get(column), Objects.requireNonNull(current).get(column),
                            column + " of " + where);
                }
                checked.add(where);
            }
        }
        assertEquals((CLIENTS + 1) * 3, checked.size());
    }

    @Test
    @DisplayName("Assists count only the realm's kills, where the previous function counted every realm's")
    void assistsCountOnlyThisRealm() {
        boolean anotherRealmCounted = false;
        for (long id = FIRST; id < FIRST + CLIENTS; id++) {
            for (int realm : REALMS) {
                final boolean hasStats = id != NO_STATS && !INVALID_STATS.contains(id + "/" + realm);
                final int expected = hasStats ? ASSISTS_BY_REALM.getOrDefault(realm, Map.of()).getOrDefault(id, 0) : 0;
                final int previous = hasStats ? ASSISTS_EVERYWHERE.getOrDefault(id, 0) : 0;

                assertEquals(expected, assists("get_combat_data", id, realm), "assists of client " + id + " in realm " + realm);
                assertEquals(previous, assists("previous_get_combat_data", id, realm), "the previous function counted every realm");
                anotherRealmCounted |= previous != expected;
            }
        }
        assertTrue(anotherRealmCounted, "the fixture has assists in both realms");
    }

    private static int assists(String function, long client, int realm) {
        return sql.fetchOne("SELECT assists FROM " + function + "(?, ?)", uuid(client), realm).get(0, Integer.class);
    }

    private static List<String> players() {
        final List<String> players = new ArrayList<>();
        for (long id = FIRST; id < FIRST + CLIENTS; id++) {
            players.add(uuid(id));
        }
        players.add("00000000-0000-0000-0000-000000000000");
        return players;
    }

    private static long other(Random random, long not) {
        long id;
        do {
            id = FIRST + random.nextInt(CLIENTS);
        } while (id == not);
        return id;
    }

    private static String uuid(long id) {
        return String.format("00000000-0000-0000-0000-%012d", id);
    }

    /** The function as a shipped migration defined it, renamed so it sits beside the current one. */
    private static String previous(String migration, String function) {
        try (InputStream in = CombatDataFunctionTest.class.getClassLoader().getResourceAsStream(migration)) {
            final String text = new String(Objects.requireNonNull(in, migration).readAllBytes(), StandardCharsets.UTF_8);
            final int start = text.indexOf("CREATE OR REPLACE FUNCTION " + function + "(");
            final int end = text.indexOf("$$;", text.indexOf("AS $$", start) + "AS $$".length());
            return text.substring(start, end + 3).replace("FUNCTION " + function + "(", "FUNCTION previous_" + function + "(");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
