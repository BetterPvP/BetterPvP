package me.mykindos.betterpvp.core.framework.feature;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.postgresql.ds.common.BaseDataSource;
import me.mykindos.betterpvp.core.database.AsyncDSLContext;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.connection.IDatabaseConnection;
import org.flywaydb.core.Flyway;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * One embedded Postgres for the whole test run, handing each harness an empty database of its own. Needs no Docker.
 */
public final class TestPostgres {

    private static final String CORE_MIGRATIONS = "classpath:core-migrations/postgres/";
    private static final AtomicInteger DATABASES = new AtomicInteger();
    private static EmbeddedPostgres postgres;

    private TestPostgres() {
    }

    /**
     * A new database with core's migrations and the plugin's at {@code location} applied, or core's alone when it is null,
     * behind a {@link Database} whose queries run on the calling thread so a test sees their results as soon as the call
     * returns.
     */
    public static Database create(@Nullable String location, @NotNull String table) {
        final DataSource source = migrated(location, table);
        final IDatabaseConnection connection = new IDatabaseConnection() {
            @Override
            public void runDatabaseMigrations(ClassLoader classLoader, String location, String table) {
                migrate(source, classLoader, location, table, null);
            }

            @Override
            public DataSource getDataSource() {
                return source;
            }
        };

        return new Database(null, connection) {
            @Override
            public AsyncDSLContext getAsyncDslContext() {
                return new AsyncDSLContext(connection, Runnable::run);
            }

            @Override
            public AsyncDSLContext getAsyncDslContext(Executor executor) {
                return getAsyncDslContext();
            }
        };
    }

    /**
     * A new, empty database with core's migrations applied, then the plugin's at {@code location} unless it is null, the
     * way a server applies them at startup.
     */
    static DataSource migrated(@Nullable String location, @NotNull String table) {
        final DataSource source = coreUpTo(null);
        if (location != null) {
            migrate(source, TestPostgres.class.getClassLoader(), location, table, null);
        }
        return source;
    }

    /**
     * A new database with core's migrations applied up to and including {@code version}, or all of them when it is null,
     * so a test can write rows the way older code did and then {@link #migrateCore} over them.
     */
    public static DataSource coreUpTo(@Nullable String version) {
        final String name = "harness_" + DATABASES.incrementAndGet();
        try (Connection connection = server().getPostgresDatabase().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + name);
        } catch (SQLException e) {
            throw new IllegalStateException("Could not create " + name, e);
        }

        final DataSource source = pooled(name);
        migrate(source, TestPostgres.class.getClassLoader(), CORE_MIGRATIONS, "global", version);
        return source;
    }

    /** Applies the rest of core's migrations to a database from {@link #coreUpTo}. */
    public static void migrateCore(@NotNull DataSource source) {
        migrate(source, TestPostgres.class.getClassLoader(), CORE_MIGRATIONS, "global", null);
    }

    /**
     * Applies a plugin's migrations at {@code location} up to and including {@code version}, or all of them when it is
     * null, so a test can write rows under an older schema and then migrate over them.
     */
    public static void migrate(@NotNull DataSource source, @NotNull String location, @NotNull String table,
                               @Nullable String version) {
        migrate(source, TestPostgres.class.getClassLoader(), location, table, version);
    }

    /**
     * The database behind a pool, as a server's is. Without one every query opens a connection of its own, which starts
     * a Postgres backend, and code that queries once per row, such as loading the shops, spends seconds doing that.
     * Tests that don't {@link #close} their database leave the pool, which lets its idle connections go.
     */
    private static DataSource pooled(String name) {
        final HikariConfig config = new HikariConfig();
        config.setPoolName(name);
        final DataSource database = server().getDatabase("postgres", name);
        if (database instanceof BaseDataSource driver) {
            // As a server's pool does, so batch inserts reach Postgres as multi-row inserts here too
            driver.setReWriteBatchedInserts(true);
        }
        config.setDataSource(database);
        config.setMaximumPoolSize(4);
        config.setMinimumIdle(0);
        config.setIdleTimeout(TimeUnit.SECONDS.toMillis(10));
        return new HikariDataSource(config);
    }

    /** Closes the pool behind {@code database}, giving its connections back to the server. */
    public static void close(@NotNull Database database) {
        if (database.getConnection().getDataSource() instanceof HikariDataSource pool) {
            pool.close();
        }
    }

    private static void migrate(DataSource source, ClassLoader classLoader, String location, String table,
                                @Nullable String target) {
        Flyway.configure(classLoader)
                .target(target == null ? "latest" : target)
                .table(table + "_schema_history")
                .dataSource(source)
                .locations(location)
                .baselineOnMigrate(true)
                .outOfOrder(true)
                // Flyway otherwise holds its lock in an open transaction, which CREATE INDEX CONCURRENTLY waits on forever
                .configuration(Map.of("flyway.postgresql.transactional.lock", "false"))
                .load()
                .migrate();
    }

    private static synchronized EmbeddedPostgres server() {
        if (postgres == null) {
            try {
                // Room for the pools of tests that never close their database, until their idle connections go
                postgres = EmbeddedPostgres.builder().setServerConfig("max_connections", "300").start();
            } catch (IOException e) {
                throw new UncheckedIOException("Could not start the embedded Postgres", e);
            }
        }
        return postgres;
    }

}
