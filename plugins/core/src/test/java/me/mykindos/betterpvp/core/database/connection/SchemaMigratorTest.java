package me.mykindos.betterpvp.core.database.connection;

import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SchemaMigratorTest {

    private static final String CORE = "classpath:core-migrations/postgres/";
    private static final String FULL = "classpath:migrator/full/";
    private static final String GAP = "classpath:migrator/gap/";
    private static final ClassLoader LOADER = SchemaMigratorTest.class.getClassLoader();

    @Test
    void upToDateBootReadsEveryModuleInOneStatementAndRunsNoFlyway() {
        final DataSource source = TestPostgres.coreUpTo(null);
        new SchemaMigrator(source).migrate(LOADER, FULL, "plugin");

        final CountingDataSource counting = new CountingDataSource(source);
        final SchemaMigrator migrator = new SchemaMigrator(counting.proxy());
        migrator.migrate(LOADER, CORE, "global");
        migrator.migrate(LOADER, FULL, "plugin");

        assertEquals(List.of("executeQuery"), counting.executed);
    }

    @Test
    void lowerVersionMergedLaterIsAppliedOnTheNextBoot() throws SQLException {
        final DataSource source = TestPostgres.coreUpTo(null);
        new SchemaMigrator(source).migrate(LOADER, GAP, "plugin");
        assertEquals(List.of("1", "3"), applied(source, "plugin"));

        new SchemaMigrator(source).migrate(LOADER, FULL, "plugin");

        assertEquals(List.of("1", "3", "2"), applied(source, "plugin"));
        assertEquals(1, count(source, "SELECT count(*) FROM pg_tables WHERE tablename = 'migrator_two'"));
    }

    @Test
    void coreMigratesOncePerBoot() {
        final CountingDataSource counting = new CountingDataSource(TestPostgres.coreUpTo(null));
        final SchemaMigrator migrator = new SchemaMigrator(counting.proxy());

        migrator.migrate(LOADER, CORE, "global");
        final int afterFirst = counting.executed.size();
        migrator.migrate(LOADER, CORE, "global");

        assertEquals(afterFirst, counting.executed.size());
    }

    @Test
    void baselinedHistoryCountsVersionsAtOrBelowTheBaselineAsApplied() {
        final DataSource source = TestPostgres.coreUpTo(null);
        // As production's plugin histories are: baselined over an existing schema, then migrated past it
        Flyway.configure(LOADER).dataSource(source).table("plugin_schema_history").locations(FULL)
                .baselineOnMigrate(true).baselineVersion("2").load().migrate();

        final CountingDataSource counting = new CountingDataSource(source);
        new SchemaMigrator(counting.proxy()).migrate(LOADER, FULL, "plugin");

        assertEquals(List.of("executeQuery"), counting.executed);
    }

    @Test
    void failedMigrationRowIsRepairedAndTheMigrationRetried() throws SQLException {
        final DataSource source = TestPostgres.coreUpTo(null);
        new SchemaMigrator(source).migrate(LOADER, GAP, "plugin");
        execute(source, """
                INSERT INTO plugin_schema_history (installed_rank, version, description, type, script, checksum, installed_by,
                                                   execution_time, success)
                VALUES (10, '2', 'Two', 'SQL', 'V2__Two.sql', 0, current_user, 0, false)""");
        // migrate() alone refuses to go past the failed row
        assertThrows(FlywayException.class, () -> Flyway.configure(LOADER).dataSource(source)
                .table("plugin_schema_history").locations(FULL).outOfOrder(true).validateOnMigrate(false).load().migrate());

        new SchemaMigrator(source).migrate(LOADER, FULL, "plugin");

        assertEquals(0, count(source, "SELECT count(*) FROM plugin_schema_history WHERE NOT success"));
        assertEquals(1, count(source, "SELECT count(*) FROM pg_tables WHERE tablename = 'migrator_two'"));
    }

    @Test
    void moduleWithoutAVersionListRunsFlyway() throws SQLException {
        final DataSource source = TestPostgres.coreUpTo(null);

        new SchemaMigrator(source).migrate(LOADER, "classpath:unlisted/postgres/", "unlisted");
        new SchemaMigrator(source).migrate(LOADER, "classpath:unlisted/postgres/", "unlisted");

        assertNull(SchemaMigrator.shippedVersions(LOADER, "classpath:unlisted/postgres/"));
        assertEquals(List.of("1"), applied(source, "unlisted"));
    }

    @Test
    void coresVersionListMatchesTheMigrationsFlywayApplies() throws SQLException {
        final DataSource source = TestPostgres.coreUpTo(null);

        final SortedSet<MigrationVersion> applied = new TreeSet<>();
        applied(source, "global").forEach(version -> applied.add(MigrationVersion.fromVersion(version)));

        assertEquals(applied, SchemaMigrator.shippedVersions(LOADER, CORE));
    }

    private static List<String> applied(DataSource source, String name) throws SQLException {
        final List<String> versions = new ArrayList<>();
        try (Connection connection = source.getConnection(); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT version FROM " + name
                     + "_schema_history WHERE success AND version IS NOT NULL ORDER BY installed_rank")) {
            while (result.next()) {
                versions.add(result.getString(1));
            }
        }
        return versions;
    }

    private static int count(DataSource source, String sql) throws SQLException {
        try (Connection connection = source.getConnection(); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getInt(1);
        }
    }

    private static void execute(DataSource source, String sql) throws SQLException {
        try (Connection connection = source.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    /** Wraps a data source to record every {@code execute*} call made on the statements of its connections. */
    private static final class CountingDataSource {

        private final DataSource source;
        private final List<String> executed = new ArrayList<>();

        CountingDataSource(DataSource source) {
            this.source = source;
        }

        DataSource proxy() {
            return wrap(DataSource.class, source);
        }

        @SuppressWarnings("unchecked")
        private <T> T wrap(Class<T> type, Object target) {
            return (T) Proxy.newProxyInstance(LOADER, new Class<?>[]{type}, (proxy, method, args) -> {
                if (method.getName().startsWith("execute")) {
                    executed.add(method.getName());
                }
                final Object result;
                try {
                    result = method.invoke(target, args);
                } catch (InvocationTargetException ex) {
                    throw ex.getCause();
                }
                if (result instanceof Connection connection && method.getName().equals("getConnection")) {
                    return wrap(Connection.class, connection);
                }
                if (result instanceof CallableStatement statement) {
                    return wrap(CallableStatement.class, statement);
                }
                if (result instanceof PreparedStatement statement) {
                    return wrap(PreparedStatement.class, statement);
                }
                if (result instanceof Statement statement && type == Connection.class) {
                    return wrap(Statement.class, statement);
                }
                return result;
            });
        }
    }
}
