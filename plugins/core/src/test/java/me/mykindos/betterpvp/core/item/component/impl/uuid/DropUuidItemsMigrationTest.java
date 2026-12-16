package me.mykindos.betterpvp.core.item.component.impl.uuid;

import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Item ids live on the items and in the item logs, so the table that copied them is dropped, rows and all.
 */
@DisplayName("Dropping uuiditems")
class DropUuidItemsMigrationTest {

    /** The last core migration before the one under test. */
    private static final String BEFORE = "20261206.321.3";

    @Test
    @DisplayName("a fresh schema ends without the table")
    void freshSchema() {
        assertNull(table(DSL.using(TestPostgres.coreUpTo(null), SQLDialect.POSTGRES)));
    }

    @Test
    @DisplayName("a schema holding item ids, with the realm and namespace index, loses the table")
    void schemaWithRows() {
        final DataSource source = TestPostgres.coreUpTo(BEFORE);
        final DSLContext ctx = DSL.using(source, SQLDialect.POSTGRES);
        ctx.execute("INSERT INTO uuiditems (uuid, realm, namespace, keyname) VALUES "
                + "('5f0c9a2e-1111-4d6e-9a3b-aaaaaaaaaaaa', 6, 'champions', 'giants_broadsword'), "
                + "('5f0c9a2e-2222-4d6e-9a3b-bbbbbbbbbbbb', 6, 'core', 'rune')");

        TestPostgres.migrateCore(source);

        assertNull(table(ctx));
        assertNull(ctx.fetchValue("SELECT to_regclass('idx_uuiditems_realm_namespace')::text"));
    }

    private static String table(DSLContext ctx) {
        return (String) ctx.fetchValue("SELECT to_regclass('uuiditems')::text");
    }
}
