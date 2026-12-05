package me.mykindos.betterpvp.core.client.repository;

import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.network.Network;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Stats added by two servers to one player")
class RemoteStatsTest {

    private static Network network;
    private static DSLContext ctx;

    @BeforeAll
    static void start() throws Exception {
        MockBukkit.mock();
        network = new Network();
        ctx = DSL.using(network.getDataSource(), SQLDialect.POSTGRES);
        // The stats tables and key as core's stats migrations leave them, without the foreign keys to clients and realms
        ctx.execute("""
                CREATE FUNCTION stat_key(stat_type VARCHAR, stat_data JSONB) RETURNS BIGINT LANGUAGE sql IMMUTABLE STRICT AS $$
                    SELECT ('x' || encode(substr(sha256(convert_to(stat_type || ':' || stat_data::text, 'UTF8')), 1, 8), 'hex'))::bit(64)::bigint
                $$""");
        ctx.execute("CREATE TABLE stat_definitions (id BIGINT PRIMARY KEY, stat_type VARCHAR(127) NOT NULL, stat_data JSONB NOT NULL)");
        ctx.execute("""
                CREATE TABLE client_stat_totals (
                    client BIGINT NOT NULL, realm INTEGER NOT NULL, stat_id BIGINT NOT NULL REFERENCES stat_definitions(id),
                    stat BIGINT NOT NULL, PRIMARY KEY (client, realm, stat_id))""");
    }

    @AfterAll
    static void stop() throws Exception {
        if (network != null) {
            network.close();
        }
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("keep both, whichever server writes last")
    void additionsFromBothServersAreKept() {
        final IStat sold = stat("AUCTION_SELL_COUNT");
        // The player's own server has counted 10 sales, another server records 5 more for them
        ClientSQLLayer.addStat(ctx, 1, 1, sold, 10).execute();
        ClientSQLLayer.addStat(ctx, 1, 1, sold, 5).execute();
        ClientSQLLayer.addStat(ctx, 1, 1, sold, 2).execute();

        assertEquals(17L, total(1, "AUCTION_SELL_COUNT"));
    }

    @Test
    @DisplayName("lose nothing when both write at the same moment")
    void concurrentAdditionsAllLand() {
        final IStat kills = stat("KILLS");
        final List<CompletableFuture<Void>> writes = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            writes.add(CompletableFuture.runAsync(() -> ClientSQLLayer.addStat(ctx, 2, 1, kills, 1).execute()));
            writes.add(CompletableFuture.runAsync(() -> ClientSQLLayer.addStat(ctx, 2, 1, kills, 2).execute()));
        }
        CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new)).join();

        assertEquals(150L, total(2, "KILLS"));
    }

    private static long total(long client, String type) {
        return ctx.fetchValue("SELECT t.stat FROM client_stat_totals t JOIN stat_definitions d ON d.id = t.stat_id "
                + "WHERE t.client = ? AND d.stat_type = ?", client, type) instanceof Number n
                ? n.longValue() : -1;
    }

    private static IStat stat(String type) {
        final IStat stat = mock(IStat.class);
        when(stat.getStatType()).thenReturn(type);
        return stat;
    }
}
