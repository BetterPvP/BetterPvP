package me.mykindos.betterpvp.core.logging;

import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Log lines go to the console only, so core's migrations leave no logs, logs_context or log functions behind, unless
 * Clans has yet to copy its history out of them. Clans' own tests follow that case through to Clans' drop.
 */
class DatabaseLogsDroppedTest {

    private DataSource source;

    @AfterEach
    void tearDown() throws Exception {
        if (source instanceof AutoCloseable pool) {
            pool.close();
        }
    }

    @Test
    @DisplayName("a new database has no database logs")
    void aNewDatabaseHasNoLogs() {
        source = TestPostgres.coreUpTo(null);
        final DSLContext ctx = DSL.using(source, SQLDialect.POSTGRES);

        assertFalse(exists(ctx, "logs"));
        assertFalse(exists(ctx, "logs_context"));
        assertEquals(0, functions(ctx));
    }

    @Test
    @DisplayName("an existing database loses its logs, whatever they held")
    void anExistingDatabaseLosesItsLogs() {
        source = TestPostgres.coreUpTo("20261208.312.4");
        final DSLContext ctx = DSL.using(source, SQLDialect.POSTGRES);
        ctx.execute("INSERT INTO logs (id, realm, level, action, message, log_time) VALUES (1, 1, 'INFO', 'SHOP_BUY', 'x', 0)");
        ctx.execute("INSERT INTO logs_context (log_id, realm, context, value) VALUES (1, 1, 'Client', 'a')");
        assertEquals(2, functions(ctx));

        TestPostgres.migrateCore(source);

        assertFalse(exists(ctx, "logs"));
        assertFalse(exists(ctx, "logs_context"));
        assertEquals(0, functions(ctx));
    }

    @Test
    @DisplayName("the logs stay while Clans has yet to copy its history out of them")
    void theLogsStayUntilClansHasCopiedThem() {
        source = TestPostgres.coreUpTo("20261208.312.4");
        final DSLContext ctx = DSL.using(source, SQLDialect.POSTGRES);
        // Clans has run before, but not as far as its copy
        ctx.execute("CREATE TABLE clans_schema_history (version VARCHAR(50), success BOOLEAN NOT NULL)");
        ctx.execute("INSERT INTO clans_schema_history VALUES ('20261205.310', TRUE), ('20261207.2', FALSE)");

        TestPostgres.migrateCore(source);

        assertTrue(exists(ctx, "logs"));
        assertTrue(exists(ctx, "logs_context"));
        assertEquals(2, functions(ctx));
    }

    private static boolean exists(DSLContext ctx, String table) {
        return ctx.fetchValue(DSL.field("to_regclass({0}) IS NOT NULL", Boolean.class, DSL.val(table)));
    }

    private static int functions(DSLContext ctx) {
        return ((Number) ctx.fetchValue("SELECT COUNT(*) FROM pg_proc WHERE proname IN"
                + " ('get_log_messages_by_context_and_value', 'get_log_messages_by_context_and_action')")).intValue();
    }
}
