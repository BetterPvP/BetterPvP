package me.mykindos.betterpvp.progression.database;

import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

/** CLANS-325 loads each player's season total of every ore from core's MINE_BLOCK stats onto the season's first day. */
class MiningBackfillTest {

    private static final String MIGRATIONS = "classpath:progression-migrations/postgres/";
    private static final LocalDate SEASON_1 = LocalDate.parse("2026-04-22");
    private static final LocalDate SEASON_2 = LocalDate.parse("2026-11-26");

    private DataSource source;
    private DSLContext ctx;
    /** What the backfill should write, keyed client/season/day/material. */
    private final Map<String, Long> expected = new HashMap<>();
    private long stats;

    @BeforeEach
    void setUp() {
        source = TestPostgres.coreUpTo(null);
        TestPostgres.migrate(source, MIGRATIONS, "progression", "20261211.324");
        ctx = DSL.using(source, SQLDialect.POSTGRES);
        ctx.execute("INSERT INTO clients (id, uuid, name) VALUES (101, 'ore-1', 'One'), (102, 'ore-2', 'Two')");
        ctx.execute("INSERT INTO seasons (id, start, name) VALUES (1, ?, 'Season 1'), (2, ?, 'Season 2') ON CONFLICT (id) DO UPDATE SET start = EXCLUDED.start",
                SEASON_1, SEASON_2);
        // Two servers in season 1, as production had, and one in season 2
        ctx.execute("INSERT INTO realms (id, server, season) VALUES (6, 1, 1), (12, 2, 1), (20, 3, 2)");
        // As a server made it, though nothing ever wrote to it
        ctx.execute("CREATE TABLE progression_mining_season_1 PARTITION OF progression_mining FOR VALUES IN (1)");
    }

    @AfterEach
    void tearDown() throws Exception {
        if (source instanceof AutoCloseable pool) {
            pool.close();
        }
    }

    @Test
    @DisplayName("Each player's ores are summed across clans and servers onto the first day of the season")
    void theBackfillMatchesTheStats() {
        // One player in two clans and then none, on both season 1 servers: one total per ore
        clanMined(101, 6, "1001", "DIAMOND_ORE", 40, true);
        clanMined(101, 6, "1002", "DIAMOND_ORE", 15, true);
        clanMined(101, 12, null, "DIAMOND_ORE", 5, true);
        clanMined(101, 6, "1001", "DEEPSLATE_IRON_ORE", 22, true);
        clanMined(101, 20, "1001", "COAL_ORE", 9, true);
        clanMined(102, 6, null, "GILDED_BLACKSTONE", 3, true);
        // A server without the clans plugin records the stat unwrapped
        vanillaMined(102, 6, "GILDED_BLACKSTONE", 4, true);
        // Not ores, or not breaking them
        clanMined(101, 6, "1001", "STONE", 900, false);
        clanMined(101, 6, "1001", "AMETHYST_CLUSTER", 30, false);
        ctx.execute("INSERT INTO client_stat_totals (client, realm, stat_key, stat_type, stat_data, stat) VALUES (101, 6, ?, 'CLANS_WRAPPER', ?::jsonb, 7)",
                ++stats, "{\"clanId\": 1001, \"wrappedStat\": {\"material\": \"DIAMOND_ORE\", \"statType\": \"MINECRAFT\", \"statistic\": \"PICKUP\"}}");
        ctx.execute("INSERT INTO client_stat_totals (client, realm, stat_key, stat_type, stat_data, stat) VALUES (101, 6, ?, 'CLANS_WRAPPER', ?::jsonb, 8)",
                ++stats, "{\"clanId\": 1001, \"wrappedStat\": {\"statType\": \"ORE_MINED\"}}");

        TestPostgres.migrate(source, MIGRATIONS, "progression", null);

        final Map<String, Long> loaded = new HashMap<>();
        ctx.fetch("SELECT client, season, day, material, amount FROM progression_mining_daily").forEach(row ->
                loaded.put(row.get("client") + "/" + row.get("season") + "/" + row.get("day") + "/" + row.get("material"),
                        row.get("amount", Long.class)));
        assertEquals(Map.of(
                "101/1/" + SEASON_1 + "/DIAMOND_ORE", 60L,
                "101/1/" + SEASON_1 + "/DEEPSLATE_IRON_ORE", 22L,
                "101/2/" + SEASON_2 + "/COAL_ORE", 9L,
                "102/1/" + SEASON_1 + "/GILDED_BLACKSTONE", 7L), loaded);
        assertEquals(expected, loaded);

        for (String table : List.of("progression_mining", "progression_mining_season_1")) {
            assertNull(ctx.fetchValue("SELECT to_regclass(?)::text", table), table);
        }
        for (String function : List.of("get_top_mining_by_ore", "get_client_ores_mined")) {
            assertFalse(ctx.fetchExists(DSL.selectOne().from("pg_proc").where("proname = ?", function)), function);
        }
    }

    private void clanMined(long client, int realm, String clanId, String material, long amount, boolean ore) {
        final String clan = clanId == null ? "" : "\"clanId\": " + clanId + ", \"clanName\": \"c" + clanId + "\", ";
        insert(client, realm, "CLANS_WRAPPER", "{" + clan + "\"wrappedStat\": {\"material\": \"" + material
                + "\", \"statType\": \"MINECRAFT\", \"statistic\": \"MINE_BLOCK\"}}", material, amount, ore);
    }

    private void vanillaMined(long client, int realm, String material, long amount, boolean ore) {
        insert(client, realm, "MINECRAFT", "{\"material\": \"" + material + "\", \"statistic\": \"MINE_BLOCK\"}", material, amount, ore);
    }

    private void insert(long client, int realm, String type, String data, String material, long amount, boolean ore) {
        ctx.execute("INSERT INTO client_stat_totals (client, realm, stat_key, stat_type, stat_data, stat) VALUES (?, ?, ?, ?, ?::jsonb, ?)",
                client, realm, ++stats, type, data, amount);
        if (ore) {
            final int season = realm == 20 ? 2 : 1;
            final LocalDate day = season == 1 ? SEASON_1 : SEASON_2;
            expected.merge(client + "/" + season + "/" + day + "/" + material, amount, Long::sum);
        }
    }
}
