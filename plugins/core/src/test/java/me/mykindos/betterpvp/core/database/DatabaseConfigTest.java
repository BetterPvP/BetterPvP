package me.mykindos.betterpvp.core.database;

import com.zaxxer.hikari.HikariConfig;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DatabaseConfigTest {

    @Test
    @DisplayName("the keys a server's config already has still set the connection and the pool")
    void existingKeysStillApply() {
        final ExtendedYamlConfiguration yaml = new ExtendedYamlConfiguration();
        yaml.set("core.database.global.ip", "db.internal:5432");
        yaml.set("core.database.global.databaseName", "betterpvp");
        yaml.set("core.database.global.username", "server");
        yaml.set("core.database.global.password", "secret");
        yaml.set("core.database.global.maxPoolSize", 16);
        yaml.set("core.database.global.parameters", "sslmode=require");

        final HikariConfig hikari = DatabaseConfig.read(yaml).hikari("Clans-1");

        assertEquals("jdbc:postgresql://db.internal:5432/betterpvp?sslmode=require", hikari.getJdbcUrl());
        assertEquals("server", hikari.getUsername());
        assertEquals("secret", hikari.getPassword());
        assertEquals(16, hikari.getMaximumPoolSize());
        assertEquals("Clans-1", hikari.getPoolName());
    }

    @Test
    @DisplayName("batch inserts are rewritten, idle connections close, and leak detection is off unless asked for")
    void defaults() {
        final DatabaseConfig config = DatabaseConfig.read(new ExtendedYamlConfiguration());
        final HikariConfig hikari = config.hikari("pool");

        assertEquals("true", hikari.getDataSourceProperties().getProperty("reWriteBatchedInserts"));
        assertEquals(10, hikari.getMaximumPoolSize());
        assertEquals(2, hikari.getMinimumIdle());
        assertEquals(TimeUnit.MINUTES.toMillis(5), hikari.getIdleTimeout());
        assertEquals(TimeUnit.MINUTES.toMillis(20), hikari.getMaxLifetime());
        assertEquals(TimeUnit.MINUTES.toMillis(2), hikari.getKeepaliveTime());
        assertEquals(0, hikari.getLeakDetectionThreshold());
    }

    @Test
    @DisplayName("async queries get one thread per pooled connection unless a thread count is set")
    void threadsFollowThePool() {
        final ExtendedYamlConfiguration yaml = new ExtendedYamlConfiguration();
        yaml.set("core.database.global.maxPoolSize", 6);
        assertEquals(6, DatabaseConfig.read(yaml).threads());

        yaml.set("core.database.global.executorThreads", 12);
        assertEquals(12, DatabaseConfig.read(yaml).threads());
    }

    @Test
    @DisplayName("a pool smaller than the idle minimum keeps at most the pool")
    void idleMinimumNeverExceedsThePool() {
        final ExtendedYamlConfiguration yaml = new ExtendedYamlConfiguration();
        yaml.set("core.database.global.maxPoolSize", 1);

        assertEquals(1, DatabaseConfig.read(yaml).hikari("pool").getMinimumIdle());
    }
}
