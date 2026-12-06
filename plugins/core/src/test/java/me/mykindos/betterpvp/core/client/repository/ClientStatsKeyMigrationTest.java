package me.mykindos.betterpvp.core.client.repository;

import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.json.JSONObject;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Moves totals written under the old JSONB key into the narrow one, the way the migration runs over production, and
 * checks what servers on old and new code write afterwards.
 */
@DisplayName("Moving stat totals off the JSONB key")
class ClientStatsKeyMigrationTest {

    /** The last core migration before the one under test. */
    private static final String BEFORE = "20261206.321.3";
    private static final String CLAN_KILLS = "{\"clanName\":\"Red\",\"clanId\":5,\"wrappedStat\":{\"statType\":\"KILLS\"}}";
    /** The same data as {@link #CLAN_KILLS}, with its keys written in another order. */
    private static final String CLAN_KILLS_REORDERED = "{\"wrappedStat\":{\"statType\":\"KILLS\"},\"clanId\":5,\"clanName\":\"Red\"}";

    private static DSLContext ctx;
    private static List<String> statsBefore;
    private static long sumBefore;

    @BeforeAll
    static void migrateOverOldRows() {
        final DataSource source = TestPostgres.coreUpTo(BEFORE);
        ctx = DSL.using(source, SQLDialect.POSTGRES);
        ctx.execute("INSERT INTO realms (id, server, season) VALUES (1, 0, 0), (2, 1, 0)");
        ctx.execute("INSERT INTO clients (id, uuid, name) VALUES (101, 'a', 'One'), (102, 'b', 'Two'), (103, 'c', 'Three')");
        ctx.execute("INSERT INTO game_data (id, game, map) VALUES (77, 'CTF', 'Oakvale')");
        ctx.execute("INSERT INTO game_teams (id, client, team) VALUES (77, 101, 'RED')");
        oldWrite(101, 1, "CLANS_WRAPPER", CLAN_KILLS, 10);
        oldWrite(102, 1, "CLANS_WRAPPER", CLAN_KILLS_REORDERED, 4);
        oldWrite(101, 2, "CLANS_WRAPPER", CLAN_KILLS, 3);
        oldWrite(101, 1, "GAME_WRAPPER", "{\"gameId\":77,\"wrappedStat\":{\"statType\":\"WINS\"}}", 1);
        oldWrite(101, 1, "TIME_PLAYED", "{}", 3600);
        oldWrite(102, 1, "TIME_PLAYED", "{}", 120);
        oldWrite(103, 1, "TIME_PLAYED", "{}", 100);
        oldWrite(103, 1, "CLANS_WRAPPER", CLAN_KILLS, 7);
        statsBefore = loaded(101, 102);
        sumBefore = sum(101, 102);

        TestPostgres.migrateCore(source);
    }

    @Test
    @DisplayName("every player's stats load the same after the move, game, map and team included")
    void statsLoadTheSame() {
        assertEquals(statsBefore, loaded(101, 102));
        assertEquals(sumBefore, sum(101, 102));
    }

    @Test
    @DisplayName("every old row becomes one total keyed on its type and data, and the old table is left empty")
    void rowsMoveToTheNarrowKey() {
        assertEquals(8, ctx.fetchCount(DSL.table("client_stat_totals")));
        assertEquals(0, ctx.fetchCount(DSL.table("client_stat_totals"),
                DSL.condition("stat_key <> stat_key(stat_type, stat_data)")));
        assertEquals(0, ctx.fetchCount(DSL.table("client_stats")));
    }

    @Test
    @DisplayName("a gain a server on the old code writes adds to the moved total")
    void oldWritesAddToTheNewTotal() {
        oldWrite(103, 1, "TIME_PLAYED", "{}", 60);
        oldWrite(103, 1, "TIME_PLAYED", "{}", 40);

        assertEquals(200L, total(103, 1, "TIME_PLAYED"));
        assertEquals(0, ctx.fetchCount(DSL.table("client_stats")));
    }

    @Test
    @DisplayName("a gain the new code writes adds to the same total, whatever order its data's keys are in")
    void newWritesAddToTheSameTotal() {
        final IStat kills = mock(IStat.class);
        when(kills.getStatType()).thenReturn("CLANS_WRAPPER");
        when(kills.getJsonData()).thenReturn(new JSONObject(CLAN_KILLS_REORDERED));

        ClientSQLLayer.addStats(ctx, List.of(new ClientSQLLayer.StatGain(103, 1, kills, 5)));

        assertEquals(12L, total(103, 1, "CLANS_WRAPPER"));
        assertEquals(1, ctx.fetchCount(DSL.table("client_stat_totals"), DSL.condition("client = 103 AND realm = 1 AND stat_key = "
                + "stat_key('CLANS_WRAPPER', ?::jsonb)", CLAN_KILLS)));
    }

    /** The upsert the code before this migration ran. */
    private static void oldWrite(long client, int realm, String type, String data, long amount) {
        ctx.execute("INSERT INTO client_stats (client, realm, stattype, statdata, stat) VALUES (?, ?, ?, ?::jsonb, ?) "
                + "ON CONFLICT (client, realm, stattype, statdata) DO UPDATE SET stat = client_stats.stat + EXCLUDED.stat",
                client, realm, type, data, amount);
    }

    private static List<String> loaded(long... clients) {
        return ctx.fetch("SELECT c.id, s.realm, s.stattype, s.data::text, s.stat FROM unnest(?::bigint[]) c(id), "
                        + "get_client_stats(c.id) s ORDER BY 1, 2, 3, 4", (Object) box(clients))
                .map(row -> row.intoList().toString());
    }

    private static long sum(long... clients) {
        return ctx.fetchValue("SELECT sum(s.stat) FROM unnest(?::bigint[]) c(id), get_client_stats(c.id) s",
                (Object) box(clients)) instanceof Number number ? number.longValue() : -1;
    }

    private static long total(long client, int realm, String type) {
        return ctx.fetchValue("SELECT stat FROM get_client_stats(?) WHERE realm = ? AND stattype = ?", client, realm, type)
                instanceof Number number ? number.longValue() : -1;
    }

    private static Long[] box(long... values) {
        final Long[] boxed = new Long[values.length];
        for (int i = 0; i < values.length; i++) {
            boxed[i] = values[i];
        }
        return boxed;
    }
}
