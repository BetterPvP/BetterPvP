package me.mykindos.betterpvp.core.database;

import com.zaxxer.hikari.HikariConfig;
import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

import java.util.concurrent.TimeUnit;

/**
 * The Postgres connection and its pool, under {@code core.database.global}. The pool is built once at startup, so a
 * change here takes a restart.
 */
@Value
public class DatabaseConfig {

    private static final String PATH = "core.database.global.";

    String address;
    String databaseName;
    String username;
    String password;
    /** Extra JDBC URL parameters, such as {@code sslmode=require}. */
    String parameters;
    int maxPoolSize;
    /** The connections kept open while the server is quiet. Those above it close after {@link #idleTimeoutSeconds}. */
    int minimumIdle;
    /** Threads that run async queries. 0 means one per pooled connection, so no thread waits on the pool. */
    int executorThreads;
    int idleTimeoutSeconds;
    /** Kept below the time any network hop between the server and Postgres drops a connection. */
    int maxLifetimeSeconds;
    int keepaliveSeconds;
    /** Logs a connection held longer than this, with where it was taken. 0 is off; it takes a stack trace per borrow. */
    int leakDetectionSeconds;

    public static DatabaseConfig read(ExtendedYamlConfiguration config) {
        return new DatabaseConfig(
                config.getString(PATH + "ip", "127.0.0.1"),
                config.getString(PATH + "databaseName"),
                config.getString(PATH + "username"),
                config.getString(PATH + "password"),
                config.getString(PATH + "parameters", ""),
                config.getOrSaveInt(PATH + "maxPoolSize", 10),
                config.getOrSaveInt(PATH + "minimumIdle", 2),
                config.getOrSaveInt(PATH + "executorThreads", 0),
                config.getOrSaveInt(PATH + "idleTimeoutSeconds", 300),
                config.getOrSaveInt(PATH + "maxLifetimeSeconds", 1200),
                config.getOrSaveInt(PATH + "keepaliveSeconds", 120),
                config.getOrSaveInt(PATH + "leakDetectionSeconds", 0));
    }

    public int threads() {
        return executorThreads > 0 ? executorThreads : maxPoolSize;
    }

    public HikariConfig hikari(String poolName) {
        final HikariConfig hikari = new HikariConfig();
        hikari.setDriverClassName("org.postgresql.Driver");
        hikari.setJdbcUrl("jdbc:postgresql://" + address + "/" + databaseName
                + (parameters == null || parameters.isBlank() ? "" : "?" + parameters));
        hikari.setPoolName(poolName);
        hikari.setUsername(username);
        hikari.setPassword(password);
        hikari.setMaximumPoolSize(maxPoolSize);
        hikari.setMinimumIdle(Math.min(minimumIdle, maxPoolSize));
        hikari.setConnectionTimeout(10_000);
        hikari.setIdleTimeout(TimeUnit.SECONDS.toMillis(idleTimeoutSeconds));
        hikari.setMaxLifetime(TimeUnit.SECONDS.toMillis(maxLifetimeSeconds));
        hikari.setKeepaliveTime(TimeUnit.SECONDS.toMillis(keepaliveSeconds));
        hikari.setLeakDetectionThreshold(TimeUnit.SECONDS.toMillis(leakDetectionSeconds));
        hikari.addDataSourceProperty("prepareThreshold", "3");
        hikari.addDataSourceProperty("preparedStatementCacheQueries", "250");
        hikari.addDataSourceProperty("preparedStatementCacheSizeMiB", "5");
        // A batch of the same INSERT goes to the server as multi-row INSERTs instead of one statement per row
        hikari.addDataSourceProperty("reWriteBatchedInserts", "true");
        return hikari;
    }
}
