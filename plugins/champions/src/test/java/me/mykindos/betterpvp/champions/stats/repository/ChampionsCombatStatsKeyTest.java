package me.mykindos.betterpvp.champions.stats.repository;

import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.jooq.DSLContext;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A database built from the migrations keys champions_combat_stats the way ChampionsCombatData's upsert expects.
 */
class ChampionsCombatStatsKeyTest {

    private static Database database;
    private static DSLContext sql;

    @BeforeAll
    static void migrate() {
        database = TestPostgres.create("classpath:champions-migrations/postgres/", "champions");
        sql = database.getDslContext();
    }

    @AfterAll
    static void close() {
        TestPostgres.close(database);
    }

    @Test
    @DisplayName("champions_combat_stats has the primary key (client, realm, class)")
    void primaryKey() {
        final List<String> columns = sql.fetch("""
                        SELECT att.attname
                        FROM pg_constraint AS con
                                 CROSS JOIN LATERAL unnest(con.conkey) WITH ORDINALITY AS cols(attnum, ordinality)
                                 JOIN pg_attribute AS att ON att.attrelid = con.conrelid AND att.attnum = cols.attnum
                        WHERE con.conrelid = 'champions_combat_stats'::regclass
                          AND con.contype = 'p'
                        ORDER BY cols.ordinality""")
                .getValues(0, String.class);

        assertEquals(List.of("client", "realm", "class"), columns);
    }

    @Test
    @DisplayName("Saving a class's stats twice updates the one row")
    void upsertOnTheKey() {
        sql.execute("INSERT INTO clients (id, uuid, name) VALUES (201, '00000000-0000-0000-0000-000000000201', 'Player201')");
        for (int rating : new int[]{1_500, 1_520}) {
            sql.execute("""
                    INSERT INTO champions_combat_stats (client, realm, class, rating) VALUES (201, 1, 'KNIGHT', ?)
                    ON CONFLICT (client, realm, class) DO UPDATE SET rating = excluded.rating""", rating);
        }

        assertEquals(List.of(1_520), sql.fetch("SELECT rating FROM champions_combat_stats WHERE client = 201").getValues(0, Integer.class));
    }
}
