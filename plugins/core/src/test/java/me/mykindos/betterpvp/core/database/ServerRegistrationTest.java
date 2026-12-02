package me.mykindos.betterpvp.core.database;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.database.connection.IDatabaseConnection;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.mock;

/** Servers that start together each get an id of their own, the way the network starts. Skipped without Docker. */
class ServerRegistrationTest {

    private static final int SERVERS = 16;

    private static GenericContainer<?> postgres;
    private static DataSource source;
    private static DSLContext ctx;
    private Database database;

    @BeforeAll
    static void start() {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker is not running");
        postgres = new GenericContainer<>(DockerImageName.parse("postgres:16-alpine"))
                .withEnv("POSTGRES_PASSWORD", "test")
                .withExposedPorts(5432)
                .waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*", 2));
        postgres.start();
        final PGSimpleDataSource pg = new PGSimpleDataSource();
        pg.setUrl("jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/postgres");
        pg.setUser("postgres");
        pg.setPassword("test");
        source = pg;
        ctx = DSL.using(source, SQLDialect.POSTGRES);
        // As the baseline migration makes them
        ctx.execute("CREATE TABLE servers (id SMALLINT NOT NULL, name VARCHAR(255) NOT NULL PRIMARY KEY, CONSTRAINT servers_id_unique UNIQUE (id))");
        ctx.execute("CREATE TABLE realms (id INTEGER PRIMARY KEY, server SMALLINT NOT NULL REFERENCES servers (id), season SMALLINT NOT NULL, CONSTRAINT realms_server_season_name_unique UNIQUE (server, season))");
    }

    @AfterAll
    static void stop() {
        if (postgres != null) {
            postgres.stop();
        }
    }

    @BeforeEach
    void setUp() {
        ctx.execute("TRUNCATE realms, servers");
        ctx.execute("INSERT INTO servers (id, name) VALUES (0, 'Champions'), (157, 'event-old')");
        database = new Database(mock(Core.class), new IDatabaseConnection() {
            @Override
            public void runDatabaseMigrations(ClassLoader classLoader, String location, String name) {
            }

            @Override
            public DataSource getDataSource() {
                return source;
            }
        });
    }

    @Test
    void serversStartingTogetherEachGetTheirOwnId() throws Exception {
        for (int round = 0; round < 10; round++) {
            final int prefix = round;
            final List<Integer> ids = together(server -> database.getServerId("event-" + prefix + "-" + server));
            assertEquals(SERVERS, new HashSet<>(ids).size(), "two servers were given the same id: " + ids);
        }
    }

    @Test
    void aServerThatRegistersAgainKeepsItsId() throws Exception {
        final int first = database.getServerId("hub-1");
        final List<Integer> again = together(server -> database.getServerId("hub-1"));
        assertEquals(Set.of(first), new HashSet<>(again));
        assertEquals(157, database.getServerId("event-old"));
    }

    @Test
    void realmsMadeTogetherEachGetTheirOwnId() throws Exception {
        final List<Integer> servers = new ArrayList<>();
        for (int server = 0; server < SERVERS; server++) {
            servers.add(database.getServerId("realm-host-" + server));
        }
        final List<Integer> realms = together(server -> database.getRealmId(servers.get(server), 1));
        assertEquals(SERVERS, new HashSet<>(realms).size(), "two realms were given the same id: " + realms);
    }

    /** Runs {@code register} for every server at the same moment and collects what each got. */
    private static List<Integer> together(Registration register) throws Exception {
        final CyclicBarrier start = new CyclicBarrier(SERVERS);
        final ExecutorService threads = Executors.newFixedThreadPool(SERVERS);
        try {
            final List<CompletableFuture<Integer>> registered = new ArrayList<>();
            for (int server = 0; server < SERVERS; server++) {
                final int index = server;
                registered.add(CompletableFuture.supplyAsync(() -> {
                    try {
                        start.await();
                        return register.id(index);
                    } catch (Exception exception) {
                        throw new IllegalStateException(exception);
                    }
                }, threads));
            }
            return registered.stream().map(CompletableFuture::join).toList();
        } finally {
            threads.shutdownNow();
        }
    }

    @FunctionalInterface
    private interface Registration {
        int id(int server) throws Exception;
    }
}
