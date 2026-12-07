package me.mykindos.betterpvp.core.client.repository;

import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.client.stats.impl.clans.ClanWrapperStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.DamageModifierStat;
import me.mykindos.betterpvp.core.client.stats.impl.dungeons.DungeonWrapperStat;
import me.mykindos.betterpvp.core.client.stats.impl.game.GameTeamMapWrapperStat;
import me.mykindos.betterpvp.core.client.stats.impl.utility.Relation;
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.modifiers.DamageOperator;
import me.mykindos.betterpvp.core.combat.modifiers.ModifierType;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.json.JSONObject;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.util.List;
import java.util.function.DoubleFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Rounds the damage modifier numbers stored by older code and merges the totals that become the same stat, the way the
 * migration runs over production, then checks what the game writes afterwards. Clients 101 and 102 are only read;
 * 103 and 104 are written to by the tests that check new writes.
 */
@DisplayName("Rounding stored damage modifier numbers")
class RoundDamageModifiersMigrationTest {

    /** The last core migration before the one under test. */
    private static final String BEFORE = "20261210.320.2";
    private static final String READER = "stats_reader_327";
    private static final DamageCause SWORD = mock(DamageCause.class);

    private static DSLContext ctx;
    private static List<String> sumsBefore;
    private static List<String> otherStatsBefore;
    private static List<String> loadedSumBefore;

    @BeforeAll
    static void migrateOverOldRows() {
        when(SWORD.getName()).thenReturn("batto_do");
        final DataSource source = TestPostgres.coreUpTo(BEFORE);
        ctx = DSL.using(source, SQLDialect.POSTGRES);
        ctx.execute("INSERT INTO realms (id, server, season) VALUES (1, 0, 0), (2, 1, 0)");
        ctx.execute("INSERT INTO clients (id, uuid, name) VALUES (101, 'a', 'One'), (102, 'b', 'Two'), (103, 'c', 'Three'), "
                + "(104, 'd', 'Four')");

        // Pairs that round to the same number, at every depth the wrappers put it
        oldWrite(101, 1, RoundDamageModifiersMigrationTest::overwhelm, 0.2849, 1);
        oldWrite(101, 1, RoundDamageModifiersMigrationTest::overwhelm, 0.2801, 2);
        oldWrite(101, 1, RoundDamageModifiersMigrationTest::overwhelm, 0.285, 4);
        oldWrite(101, 1, RoundDamageModifiersMigrationTest::overwhelm, 0.2899, 5);
        oldWrite(101, 1, RoundDamageModifiersMigrationTest::inClan, 0.333, 2);
        oldWrite(101, 1, RoundDamageModifiersMigrationTest::inClan, 0.3349, 3);
        oldWrite(101, 1, RoundDamageModifiersMigrationTest::inGame, 1.004, 1);
        oldWrite(101, 1, RoundDamageModifiersMigrationTest::inGame, 0.996, 1);
        oldWrite(101, 1, RoundDamageModifiersMigrationTest::inDungeon, 0.7, 6);
        oldWrite(101, 1, RoundDamageModifiersMigrationTest::inDungeon, 0.70000001, 1);
        oldWrite(101, 1, RoundDamageModifiersMigrationTest::resistance, -19999, 3);
        // The same stat for another player and in another realm stays apart
        oldWrite(102, 1, RoundDamageModifiersMigrationTest::overwhelm, 0.2849, 10);
        oldWrite(101, 2, RoundDamageModifiersMigrationTest::overwhelm, 0.2801, 20);
        // Stats without a damage number
        rawWrite(101, 1, "TIME_PLAYED", "{}", 3600);
        rawWrite(101, 1, "CLANS_WRAPPER", "{\"clanName\":\"Red\",\"clanId\":5,\"wrappedStat\":{\"statType\":\"KILLS\"}}", 7);
        rawWrite(102, 1, "TIME_PLAYED", "{}", 120);
        // Written to after the migration
        rawWrite(103, 1, "TIME_PLAYED", "{}", 100);
        oldWrite(104, 1, RoundDamageModifiersMigrationTest::overwhelm, 0.2849, 10);
        oldWrite(104, 1, RoundDamageModifiersMigrationTest::inDungeon, 0.70000001, 5);

        ctx.execute("DO $$ BEGIN CREATE ROLE " + READER + "; EXCEPTION WHEN duplicate_object THEN NULL; END $$");
        ctx.execute("GRANT SELECT ON client_stat_totals TO " + READER);

        sumsBefore = sums();
        otherStatsBefore = statsWithoutDamageNumbers();
        loadedSumBefore = loadedSums();

        TestPostgres.migrateCore(source);
    }

    @Test
    @DisplayName("totals whose numbers round the same are added together, at every depth of wrapping")
    void roundedTotalsAreMerged() {
        assertEquals(3L, total(101, 1, overwhelm(0.28)));
        assertEquals(9L, total(101, 1, overwhelm(0.29)));
        assertEquals(5L, total(101, 1, inClan(0.33)));
        assertEquals(2L, total(101, 1, inGame(1)));
        assertEquals(7L, total(101, 1, inDungeon(0.7)));
        assertEquals(3L, total(101, 1, resistance(-19999)));
        assertEquals(8, ctx.fetchCount(DSL.table("client_stat_totals"), DSL.condition("client = 101 AND realm = 1")));
    }

    @Test
    @DisplayName("every player's total in each realm is unchanged, and players and realms stay apart")
    void sumsAreKept() {
        assertEquals(sumsBefore, sums());
        assertEquals(10L, total(102, 1, overwhelm(0.28)));
        assertEquals(20L, total(101, 2, overwhelm(0.28)));
        assertEquals(loadedSumBefore, loadedSums());
    }

    @Test
    @DisplayName("stats without a damage number are left exactly as they were")
    void otherStatsAreUntouched() {
        assertEquals(otherStatsBefore, statsWithoutDamageNumbers());
    }

    @Test
    @DisplayName("every stored number has at most two decimals and no trailing zero, and every key matches its data")
    void storedNumbersAreRounded() {
        assertEquals(0, ctx.fetchOne("SELECT count(*) FROM client_stat_totals, "
                + "jsonb_path_query(stat_data, 'strict $.**.damageOperand') AS n(v) "
                + "WHERE n.v::text ~ '\\.\\d{3,}$' OR n.v::text ~ '\\.\\d*0$'").get(0, Integer.class));
        assertEquals(0, ctx.fetchCount(DSL.table("client_stat_totals"),
                DSL.condition("stat_key <> stat_key(stat_type, stat_data)")));
    }

    @Test
    @DisplayName("a new hit with an unrounded number adds to the merged total rather than starting a row")
    void newHitsAddToTheMergedTotal() {
        final int rowsBefore = ctx.fetchCount(DSL.table("client_stat_totals"), DSL.condition("client = 104"));

        ClientSQLLayer.addStats(ctx, List.of(
                new ClientSQLLayer.StatGain(104, 1, overwhelm(0.2849), 1),
                new ClientSQLLayer.StatGain(104, 1, inDungeon(0.70000001), 2)));

        assertEquals(rowsBefore, ctx.fetchCount(DSL.table("client_stat_totals"), DSL.condition("client = 104")));
        assertEquals(11L, total(104, 1, overwhelm(0.28)));
        assertEquals(7L, total(104, 1, inDungeon(0.7)));
    }

    @Test
    @DisplayName("a server still on the old code adds to the new table through the old one")
    void oldTableStillForwards() {
        ctx.execute("INSERT INTO client_stats (client, realm, stattype, statdata, stat) VALUES (103, 1, 'TIME_PLAYED', '{}', 50)");

        assertEquals(150L, ctx.fetchOne("SELECT stat FROM client_stat_totals WHERE client = 103 AND realm = 1 "
                + "AND stat_type = 'TIME_PLAYED'").get(0, Long.class));
        assertEquals(0, ctx.fetchCount(DSL.table("client_stats")));
    }

    @Test
    @DisplayName("the totals keep their key names, delete rules, grants and room to update in place")
    void tableKeepsItsShape() {
        assertEquals(List.of("fk_client_stat_totals_client:c", "fk_client_stat_totals_realm:a",
                        "pk_client_stat_totals:PRIMARY KEY (client, realm, stat_key)"),
                ctx.fetch("SELECT conname || ':' || CASE contype WHEN 'f' THEN confdeltype::text ELSE pg_get_constraintdef(oid) END "
                                + "FROM pg_constraint WHERE conrelid = 'client_stat_totals'::regclass AND contype IN ('p', 'f') "
                                + "ORDER BY conname")
                        .getValues(0, String.class));
        assertTrue(ctx.fetchOne("SELECT 'fillfactor=90' = ANY (reloptions) FROM pg_class "
                + "WHERE oid = 'client_stat_totals'::regclass").get(0, Boolean.class));
        assertTrue(ctx.fetchOne("SELECT has_table_privilege(?, 'client_stat_totals', 'SELECT')", READER).get(0, Boolean.class));
        assertTrue(ctx.fetchOne("SELECT to_regclass('client_stat_totals_rounded') IS NULL").get(0, Boolean.class));
    }

    @Test
    @DisplayName("a fresh database migrates to the same table")
    void freshSchemaMigrates() {
        final DSLContext fresh = DSL.using(TestPostgres.coreUpTo(null), SQLDialect.POSTGRES);

        assertEquals(0, fresh.fetchCount(DSL.table("client_stat_totals")));
        assertEquals(3, fresh.fetchCount(DSL.table("pg_constraint"),
                DSL.condition("conrelid = 'client_stat_totals'::regclass AND contype IN ('p', 'f')")));
        assertTrue(fresh.fetchOne("SELECT to_regclass('client_stat_totals_rounded') IS NULL").get(0, Boolean.class));
    }

    private static DamageModifierStat overwhelm(double operand) {
        return DamageModifierStat.builder().relation(Relation.DEALT).name("Overwhelm").damageOperator(DamageOperator.FLAT)
                .modifierType(ModifierType.ABILITY).damageOperand(operand).damageCause(SWORD).build();
    }

    private static DamageModifierStat resistance(double operand) {
        return DamageModifierStat.builder().relation(Relation.RECEIVED).name("Resistance")
                .damageOperator(DamageOperator.MULTIPLIER).modifierType(ModifierType.EFFECT).damageOperand(operand)
                .damageCause(SWORD).build();
    }

    private static ClanWrapperStat inClan(double operand) {
        return ClanWrapperStat.builder().clanName("Shape").clanId(5L).wrappedStat(overwhelm(operand)).build();
    }

    private static GameTeamMapWrapperStat inGame(double operand) {
        return GameTeamMapWrapperStat.builder().gameId(77L).wrappedStat(overwhelm(operand)).build();
    }

    private static DungeonWrapperStat inDungeon(double operand) {
        return DungeonWrapperStat.builder().dungeonName("Duskmire Pinnacle").wrappedStat(inClan(operand)).build();
    }

    /**
     * What the code before this change wrote: the stat's data with the number as it came, unrounded. The stat is built
     * the same way, then its number is put back.
     */
    private static void oldWrite(long client, int realm, DoubleFunction<IStat> stat, double operand, long amount) {
        final IStat built = stat.apply(operand);
        final JSONObject data = built.getJsonData();
        JSONObject inner = data;
        while (inner.has("wrappedStat")) {
            inner = inner.getJSONObject("wrappedStat");
        }
        inner.put("damageOperand", operand);
        rawWrite(client, realm, built.getStatType(), data.toString(), amount);
    }

    private static void rawWrite(long client, int realm, String type, String data, long amount) {
        final IStat stat = mock(IStat.class);
        when(stat.getStatType()).thenReturn(type);
        when(stat.getJsonData()).thenReturn(new JSONObject(data));
        ClientSQLLayer.addStats(ctx, List.of(new ClientSQLLayer.StatGain(client, realm, stat, amount)));
    }

    /** The stored total of {@code stat} as the game keys it now. */
    private static long total(long client, int realm, IStat stat) {
        final Record total = ctx.fetchOne("SELECT stat FROM client_stat_totals WHERE client = ? AND realm = ? "
                + "AND stat_key = stat_key(?, ?::jsonb)", client, realm, stat.getStatType(), stat.getJsonData().toString());
        return total == null ? -1 : total.get(0, Long.class);
    }

    private static List<String> sums() {
        return ctx.fetch("SELECT client, realm, sum(stat) FROM client_stat_totals WHERE client IN (101, 102) "
                + "GROUP BY 1, 2 ORDER BY 1, 2").map(row -> row.intoList().toString());
    }

    private static List<String> loadedSums() {
        return ctx.fetch("SELECT c.id, sum(s.stat) FROM unnest(ARRAY[101, 102]::bigint[]) c(id), get_client_stats(c.id) s "
                + "GROUP BY 1 ORDER BY 1").map(row -> row.intoList().toString());
    }

    private static List<String> statsWithoutDamageNumbers() {
        return ctx.fetch("SELECT client, realm, stat_key, stat_type, stat_data::text, stat FROM client_stat_totals "
                        + "WHERE client IN (101, 102) AND NOT jsonb_path_exists(stat_data, 'strict $.**.damageOperand') "
                        + "ORDER BY 1, 2, 3")
                .map(row -> row.intoList().toString());
    }
}
