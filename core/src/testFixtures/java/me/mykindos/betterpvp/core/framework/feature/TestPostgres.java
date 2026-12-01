package me.mykindos.betterpvp.core.framework.feature;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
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
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * One embedded Postgres for the whole test run, handing each harness an empty database of its own. Needs no Docker.
 */
public final class TestPostgres {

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
                migrate(source, classLoader, location, table);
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
        final String name = "harness_" + DATABASES.incrementAndGet();
        try (Connection connection = server().getPostgresDatabase().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + name);
        } catch (SQLException e) {
            throw new IllegalStateException("Could not create " + name, e);
        }

        final DataSource source = server().getDatabase("postgres", name);
        final ClassLoader classLoader = TestPostgres.class.getClassLoader();
        migrate(source, classLoader, "classpath:core-migrations/postgres/", "global");
        if (location != null) {
            migrate(source, classLoader, location, table);
        }
        return source;
    }

    private static void migrate(DataSource source, ClassLoader classLoader, String location, String table) {
        Flyway.configure(classLoader)
                .table(table + "_schema_history")
                .dataSource(source)
                .locations(location)
                .baselineOnMigrate(true)
                .load()
                .migrate();
    }

    private static synchronized EmbeddedPostgres server() {
        if (postgres == null) {
            try {
                postgres = EmbeddedPostgres.start();
            } catch (IOException e) {
                throw new UncheckedIOException("Could not start the embedded Postgres", e);
            }
        }
        return postgres;
    }

}
