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
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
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
    private static final Map<String, String> TEMPLATES = new HashMap<>();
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
        final String name = "harness_" + DATABASES.incrementAndGet();
        // Under the template's lock, so no copy starts while another test is still migrating it
        synchronized (TestPostgres.class) {
            execute("CREATE DATABASE " + name + " TEMPLATE " + template(location, table));
        }
        return pooled(name);
    }

    /**
     * A new database with core's migrations applied up to and including {@code version}, or all of them when it is null,
     * so a test can write rows the way older code did and then {@link #migrateCore} over them.
     */
    public static DataSource coreUpTo(@Nullable String version) {
        if (version == null) {
            return migrated(null, "global");
        }
        final String name = "harness_" + DATABASES.incrementAndGet();
        execute("CREATE DATABASE " + name);
        final DataSource source = pooled(name);
        migrate(source, TestPostgres.class.getClassLoader(), CORE_MIGRATIONS, "global", version);
        return source;
    }

    /**
     * A database with the migrations applied once, which {@link #migrated} copies. Applying them took most of a second
     * for each harness, and copying takes milliseconds. Nothing stays connected to it, since Postgres only copies a
     * database no one is using.
     */
    private static synchronized String template(@Nullable String location, @NotNull String table) {
        return TEMPLATES.computeIfAbsent(location == null ? "" : location + "|" + table, key -> {
            final String name = "template_" + TEMPLATES.size();
            execute("CREATE DATABASE " + name);
            final DataSource source = server().getDatabase("postgres", name);
            final ClassLoader classLoader = TestPostgres.class.getClassLoader();
            migrate(source, classLoader, CORE_MIGRATIONS, "global", null);
            if (location != null) {
                migrate(source, classLoader, location, table, null);
            }
            return name;
        });
    }

    private static void execute(String sql) {
        try (Connection connection = server().getPostgresDatabase().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException e) {
            throw new IllegalStateException("Could not run " + sql, e);
        }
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

    /**
     * Starts a Postgres of this JVM's own, one JVM at a time. It picks a free port some time before it listens there. Two
     * that start together can pick the same one, and the slower then counts the other's server as its own.
     */
    public static synchronized EmbeddedPostgres start(@NotNull EmbeddedPostgres.Builder builder) throws IOException {
        // One for each user, since the first one to create it is the only one who can write to it
        final Path file = Path.of(System.getProperty("java.io.tmpdir"),
                "betterpvp-test-postgres-" + System.getProperty("user.name") + ".lock");
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             FileLock ignored = channel.lock()) {
            return builder.start();
        }
    }

    private static synchronized EmbeddedPostgres server() {
        if (postgres == null) {
            try {
                // Room for the pools of tests that never close their database, until their idle connections go
                // Nothing it writes has to survive a crash, so it never waits for the disk
                postgres = start(EmbeddedPostgres.builder()
                        .setServerConfig("max_connections", "300")
                        .setServerConfig("fsync", "off")
                        .setServerConfig("synchronous_commit", "off")
                        .setServerConfig("full_page_writes", "off"));
            } catch (IOException e) {
                throw new UncheckedIOException("Could not start the embedded Postgres", e);
            }
        }
        return postgres;
    }

}
