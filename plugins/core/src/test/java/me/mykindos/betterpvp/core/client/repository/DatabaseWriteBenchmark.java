package me.mykindos.betterpvp.core.client.repository;

import com.zaxxer.hikari.HikariDataSource;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.FixedConfig;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.DatabaseConfig;
import me.mykindos.betterpvp.core.database.connection.IDatabaseConnection;
import me.mykindos.betterpvp.core.database.jooq.tables.records.WorldLogsMetadataRecord;
import me.mykindos.betterpvp.core.database.jooq.tables.records.WorldLogsRecord;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import org.jooq.DSLContext;
import org.jooq.Record2;
import org.jooq.impl.DSL;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

import static me.mykindos.betterpvp.core.database.jooq.Tables.WORLD_LOGS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.WORLD_LOGS_METADATA;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Times a full server's property and stat flush and a busy second of world logs against a real database, such as a
 * copy of the production replica. It writes to that database, so never point it at one that matters. Skipped unless
 * BPVP_BENCH_ADDRESS (host:port) is set, with BPVP_BENCH_DATABASE, BPVP_BENCH_USER and BPVP_BENCH_PASSWORD.
 */
class DatabaseWriteBenchmark {

    private static final int PLAYERS = 100;
    private static final int CLIENT_PROPERTIES = 18;
    private static final int GAMER_PROPERTIES = 7;
    private static final int STATS_PER_PLAYER = 50;
    private static final int WORLD_LOGS_PER_SECOND = 1_000;
    private static final int WARMUP = 3;
    private static final int RUNS = 10;
    private static final int REALM_ID = 12;

    private static HikariDataSource source;
    private static Database database;
    private static Realm previousRealm;
    private static Realm realm;
    private static final List<Client> clients = new ArrayList<>();
    private static final List<IStat> stats = new ArrayList<>();
    private static final AtomicLong logIds = new AtomicLong(System.currentTimeMillis() * 1_000);

    @BeforeAll
    static void connect() {
        final String address = System.getenv("BPVP_BENCH_ADDRESS");
        assumeTrue(address != null && !address.isBlank(), "BPVP_BENCH_ADDRESS is not set");
        // The pool a server opens, from the same settings
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("core.database.global.ip", address);
        config.set("core.database.global.databaseName", System.getenv("BPVP_BENCH_DATABASE"));
        config.set("core.database.global.username", System.getenv("BPVP_BENCH_USER"));
        config.set("core.database.global.password", System.getenv("BPVP_BENCH_PASSWORD"));
        source = new HikariDataSource(DatabaseConfig.read(config).hikari("bench"));
        final IDatabaseConnection connection = new IDatabaseConnection() {
            @Override
            public void runDatabaseMigrations(ClassLoader classLoader, String location, String table) {
            }

            @Override
            public DataSource getDataSource() {
                return source;
            }
        };
        database = new Database(null, connection);
        realm = new Realm(REALM_ID, new Server(0, "Bench"), new Season(0, "Bench", LocalDate.now()));
        previousRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(realm);

        final DSLContext ctx = database.getDslContext();
        for (Record2<Long, String> row : ctx.select(DSL.field("id", Long.class), DSL.field("uuid", String.class))
                .from("clients")
                .where("id IN (SELECT client FROM client_properties GROUP BY client HAVING count(*) >= 15)")
                .orderBy(DSL.field("id"))
                .limit(PLAYERS)
                .fetch()) {
            final Client client = mock(Client.class);
            final Gamer gamer = mock(Gamer.class);
            when(client.getId()).thenReturn(row.value1());
            when(client.getUuid()).thenReturn(row.value2());
            when(gamer.getId()).thenReturn(row.value1());
            when(gamer.getUuid()).thenReturn(row.value2());
            when(client.getGamer()).thenReturn(gamer);
            clients.add(client);
            // Each player is held under a lease the writes carry, as on a live server
            ctx.execute("INSERT INTO player_states VALUES (?::uuid, 1, 0, '{}') ON CONFLICT (client) DO UPDATE SET version = 1",
                    row.value2());
        }
        for (Record2<String, String> row : ctx.select(DSL.field("stat_type", String.class), DSL.field("stat_data::text", String.class))
                .from("client_stat_totals")
                .groupBy(DSL.field("stat_type"), DSL.field("stat_data"))
                .orderBy(DSL.count().desc())
                .limit(STATS_PER_PLAYER)
                .fetch()) {
            final IStat stat = mock(IStat.class);
            when(stat.getStatType()).thenReturn(row.value1());
            when(stat.getJsonData()).thenReturn(new JSONObject(row.value2()));
            stats.add(stat);
        }
        ctx.execute("CREATE TABLE IF NOT EXISTS world_logs_realm_" + REALM_ID + " PARTITION OF world_logs FOR VALUES IN (" + REALM_ID + ")");
        ctx.execute("CREATE TABLE IF NOT EXISTS world_logs_metadata_realm_" + REALM_ID + " PARTITION OF world_logs_metadata FOR VALUES IN (" + REALM_ID + ")");
    }

    @AfterAll
    static void close() {
        if (source != null) {
            Core.setCurrentRealm(previousRealm);
            source.close();
        }
    }

    @Test
    void benchmark() {
        final ClientWrites writes = new ClientWrites(database, FixedConfig.of(ClientConfig.read(new ExtendedYamlConfiguration())));
        System.out.printf("BENCH players=%d properties=%d stats=%d url=%s%n", clients.size(),
                clients.size() * (CLIENT_PROPERTIES + GAMER_PROPERTIES), clients.size() * stats.size(), source.getJdbcUrl());

        time("property flush", () -> {
            final long value = System.nanoTime();
            for (Client client : clients) {
                for (int i = 0; i < CLIENT_PROPERTIES; i++) {
                    writes.saveProperty(client, "BENCH_CLIENT_" + i, value, 1_000L);
                }
                for (int i = 0; i < GAMER_PROPERTIES; i++) {
                    writes.saveGamerProperty(client.getGamer(), "BENCH_GAMER_" + i, value, 1_000L);
                }
            }
            return () -> writes.flushAll(false).join();
        });

        time("stat flush", () -> {
            final Set<Client> withGains = new HashSet<>();
            for (Client client : clients) {
                final Map<IStat, Long> gains = new HashMap<>();
                stats.forEach(stat -> gains.put(stat, 1L));
                final StatContainer container = mock(StatContainer.class);
                when(container.getClient()).thenReturn(client);
                when(container.takeUnsaved()).thenReturn(gains);
                when(client.getStatContainer()).thenReturn(container);
                withGains.add(client);
            }
            return () -> writes.flushStats(withGains, realm).join();
        });

        time("world log batch", () -> {
            final DSLContext ctx = database.getDslContext();
            final List<WorldLogsRecord> logs = new ArrayList<>();
            final List<WorldLogsMetadataRecord> metadata = new ArrayList<>();
            for (int i = 0; i < WORLD_LOGS_PER_SECOND; i++) {
                final long id = logIds.incrementAndGet();
                final WorldLogsRecord log = ctx.newRecord(WORLD_LOGS);
                log.setId(id);
                log.setRealm(REALM_ID);
                log.setWorld("world");
                log.setBlockX(i);
                log.setBlockY(64);
                log.setBlockZ(-i);
                log.setAction("BLOCK_BREAK");
                log.setMaterial("STONE");
                log.setBlockData("minecraft:stone");
                log.setTime(System.currentTimeMillis());
                logs.add(log);
                for (String key : List.of("PlayerName", "PlayerUUID")) {
                    final WorldLogsMetadataRecord meta = ctx.newRecord(WORLD_LOGS_METADATA);
                    meta.setLogId(id);
                    meta.setRealm(REALM_ID);
                    meta.setMetaKey(key);
                    meta.setMetaValue(UUID.randomUUID().toString());
                    metadata.add(meta);
                }
            }
            return () -> ctx.transaction(config -> {
                DSL.using(config).batchInsert(logs).execute();
                DSL.using(config).batchInsert(metadata).execute();
            });
        });
    }

    /** Runs a warm-up, then prints the median and fastest of the timed runs. Setup is not timed. */
    private static void time(String name, Supplier<Runnable> setup) {
        final List<Double> millis = new ArrayList<>();
        for (int i = 0; i < WARMUP + RUNS; i++) {
            final Runnable run = setup.get();
            final long start = System.nanoTime();
            run.run();
            if (i >= WARMUP) {
                millis.add((System.nanoTime() - start) / 1e6);
            }
        }
        millis.sort(Double::compare);
        System.out.printf("BENCH %-16s median %8.1f ms   min %8.1f ms%n", name, millis.get(millis.size() / 2), millis.getFirst());
    }
}
