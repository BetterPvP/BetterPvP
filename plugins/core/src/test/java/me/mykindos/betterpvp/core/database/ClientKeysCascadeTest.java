package me.mykindos.betterpvp.core.database;

import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.sql.DataSource;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * CLANS-320: a client's rows go with the client, so deleting one no longer fails on a table whose key didn't cascade.
 */
class ClientKeysCascadeTest {

    /** The last core migration before the one under test. */
    private static final String BEFORE = "20261208.312.4";

    private static DSLContext ctx;

    @BeforeAll
    static void migrateOverAnOrphan() {
        final DataSource source = TestPostgres.coreUpTo(BEFORE);
        ctx = DSL.using(source, SQLDialect.POSTGRES);
        ctx.execute("INSERT INTO realms (id, server, season) VALUES (1, 0, 0)");
        ctx.execute("INSERT INTO clients (id, uuid, name) VALUES (101, 'a', 'One'), (102, 'b', 'Two')");
        // Client 999 was deleted while achievement_completions had no key to clients
        completion(1, 999);
        completion(2, 102);

        TestPostgres.migrateCore(source);
    }

    @Test
    @DisplayName("Completions of a client that no longer exists are removed before the key is added")
    void orphanedCompletionsAreRemoved() {
        assertEquals(List.of(102L), ctx.fetch("SELECT client FROM achievement_completions ORDER BY id").getValues(0, Long.class));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"offline_messages", "game_teams", "achievement_completions", "client_stat_totals"})
    @DisplayName("The client key cascades and is checked")
    void keyCascades(String table) {
        assertEquals(List.of("c:true"), ctx.fetch("""
                        SELECT con.confdeltype || ':' || con.convalidated
                        FROM pg_constraint AS con
                                 JOIN pg_attribute AS att ON att.attrelid = con.conrelid AND att.attnum = ANY (con.conkey)
                        WHERE con.conrelid = ?::regclass
                          AND con.contype = 'f'
                          AND con.confrelid = 'clients'::regclass
                          AND att.attname = 'client'""", table).getValues(0, String.class));
    }

    @Test
    @DisplayName("Deleting a client deletes its rows instead of failing")
    void deletingAClientDeletesItsRows() {
        ctx.execute("INSERT INTO offline_messages (client, time_sent, action, message) VALUES (101, 0, 'NONE', 'hi')");
        ctx.execute("INSERT INTO game_data (id, game, map) VALUES (77, 'CTF', 'Oakvale')");
        ctx.execute("INSERT INTO game_teams (id, client, team) VALUES (77, 101, 'RED')");
        ctx.execute("INSERT INTO client_stat_totals (client, realm, stat_key, stat_type, stat) VALUES (101, 1, 1, 'KILLS', 3)");
        completion(3, 101);

        ctx.execute("DELETE FROM clients WHERE id = 101");

        for (String table : List.of("offline_messages", "game_teams", "client_stat_totals", "achievement_completions")) {
            assertEquals(0, ctx.fetchCount(DSL.table(table), DSL.field("client").eq(101L)), table);
        }
    }

    private static void completion(long id, long client) {
        ctx.execute("INSERT INTO achievement_completions (id, client, namespace, keyname, timestamp) VALUES (?, ?, 'core', 'death_5', now())",
                id, client);
    }
}
