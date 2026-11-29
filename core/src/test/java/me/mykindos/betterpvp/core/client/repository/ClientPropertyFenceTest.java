package me.mykindos.betterpvp.core.client.repository;

import me.mykindos.betterpvp.sessions.SessionProtocol;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** A property write queued under one lease cannot overwrite what the next owner wrote. Skipped without Docker. */
class ClientPropertyFenceTest {

    private static final long OLD_EPOCH = 1_000;
    private static final long NEW_EPOCH = 2_000;

    private static GenericContainer<?> postgres;
    private static DSLContext ctx;

    @BeforeAll
    static void start() {
        final boolean docker = DockerClientFactory.instance().isDockerAvailable();
        assumeTrue(docker, "Docker is not running");
        postgres = new GenericContainer<>(DockerImageName.parse("postgres:16-alpine"))
                .withEnv("POSTGRES_PASSWORD", "test")
                .withExposedPorts(5432)
                .waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*", 2));
        postgres.start();
        final PGSimpleDataSource source = new PGSimpleDataSource();
        source.setUrl("jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/postgres");
        source.setUser("postgres");
        source.setPassword("test");
        ctx = DSL.using(source, SQLDialect.POSTGRES);
        ctx.execute("CREATE TABLE player_states (client UUID PRIMARY KEY, version BIGINT NOT NULL, saved_at BIGINT NOT NULL, state JSONB NOT NULL)");
        ctx.execute("CREATE TABLE client_properties (client BIGINT NOT NULL, property VARCHAR(255) NOT NULL, value VARCHAR(255), PRIMARY KEY (client, property))");
        ctx.execute("CREATE TABLE gamer_properties (client BIGINT NOT NULL, realm INTEGER NOT NULL, property VARCHAR(255) NOT NULL, value VARCHAR(255), PRIMARY KEY (client, realm, property))");
    }

    @AfterAll
    static void stop() {
        if (postgres != null) {
            postgres.stop();
        }
    }

    @Test
    void aLateWriteFromTheOldOwnerLosesToTheNewOwner() {
        final UUID player = UUID.randomUUID();
        final long client = player.getMostSignificantBits();
        fence(player, SessionProtocol.firstVersion(OLD_EPOCH));
        ClientSQLLayer.clientProperty(ctx, client, player, "SIDEBAR", "OLD", ceiling(OLD_EPOCH)).execute();

        // The new owner fences the player and writes
        fence(player, SessionProtocol.firstVersion(NEW_EPOCH));
        ClientSQLLayer.clientProperty(ctx, client, player, "SIDEBAR", "NEW", ceiling(NEW_EPOCH)).execute();

        // The old owner's write that was still queued lands last
        ClientSQLLayer.clientProperty(ctx, client, player, "SIDEBAR", "STALE", ceiling(OLD_EPOCH)).execute();
        ClientSQLLayer.clientProperty(ctx, client, player, "TIPS", "STALE", ceiling(OLD_EPOCH)).execute();

        assertEquals("NEW", clientValue(client, "SIDEBAR"));
        assertEquals(null, clientValue(client, "TIPS"));
    }

    @Test
    void aLateGamerWriteFromTheOldOwnerLosesToTheNewOwner() {
        final UUID player = UUID.randomUUID();
        final long client = player.getMostSignificantBits();
        fence(player, SessionProtocol.firstVersion(NEW_EPOCH));
        ClientSQLLayer.gamerProperty(ctx, client, player, 1, "TIME_PLAYED", "50", ceiling(NEW_EPOCH)).execute();

        ClientSQLLayer.gamerProperty(ctx, client, player, 1, "TIME_PLAYED", "10", ceiling(OLD_EPOCH)).execute();

        assertEquals("50", ctx.fetchValue("SELECT value FROM gamer_properties WHERE client = ? AND property = 'TIME_PLAYED'", client));
    }

    @Test
    void aWriteWithoutALeaseAlwaysLands() {
        final UUID player = UUID.randomUUID();
        final long client = player.getMostSignificantBits();
        fence(player, SessionProtocol.firstVersion(NEW_EPOCH));

        ClientSQLLayer.clientProperty(ctx, client, player, "RANK_NOTE", "admin", null).execute();

        assertEquals("admin", clientValue(client, "RANK_NOTE"));
    }

    private static long ceiling(long epoch) {
        return SessionProtocol.firstVersion(epoch + 1);
    }

    private static void fence(UUID player, long version) {
        ctx.execute("INSERT INTO player_states VALUES (?, ?, 0, '{}') ON CONFLICT (client) DO UPDATE SET version = excluded.version",
                player, version);
    }

    private static String clientValue(long client, String property) {
        return (String) ctx.fetchValue("SELECT value FROM client_properties WHERE client = ? AND property = ?", client, property);
    }
}
