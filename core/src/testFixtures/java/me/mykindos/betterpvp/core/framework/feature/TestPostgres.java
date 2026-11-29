package me.mykindos.betterpvp.core.framework.feature;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import me.mykindos.betterpvp.core.database.AsyncDSLContext;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.connection.IDatabaseConnection;
import org.flywaydb.core.Flyway;
import org.jetbrains.annotations.NotNull;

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
final class TestPostgres {

    private static final AtomicInteger DATABASES = new AtomicInteger();
    private static EmbeddedPostgres postgres;

    private TestPostgres() {
    }

    /**
     * A new database with core's migrations and the plugin's at {@code location} applied, behind a {@link Database} whose queries
     * run on the calling thread so a test sees their results as soon as the call returns.
     */
    static Database create(@NotNull String location, @NotNull String table) {
        final String name = "harness_" + DATABASES.incrementAndGet();
        try (Connection connection = server().getPostgresDatabase().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + name);
        } catch (SQLException e) {
            throw new IllegalStateException("Could not create " + name, e);
        }

        final DataSource source = server().getDatabase("postgres", name);
        final IDatabaseConnection connection = new IDatabaseConnection() {
            @Override
            public void runDatabaseMigrations(ClassLoader classLoader, String location, String table) {
                Flyway.configure(classLoader)
                        .table(table + "_schema_history")
                        .dataSource(source)
                        .locations(location)
                        .baselineOnMigrate(true)
                        .load()
                        .migrate();
            }

            @Override
            public DataSource getDataSource() {
                return source;
            }
        };
        connection.runDatabaseMigrations(TestPostgres.class.getClassLoader(), "classpath:core-migrations/postgres/", "global");
        connection.runDatabaseMigrations(TestPostgres.class.getClassLoader(), location, table);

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
