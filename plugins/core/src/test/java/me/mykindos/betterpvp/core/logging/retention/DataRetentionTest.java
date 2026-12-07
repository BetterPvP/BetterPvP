package me.mykindos.betterpvp.core.logging.retention;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static me.mykindos.betterpvp.core.database.jooq.Tables.LOGS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.LOGS_CONTEXT;
import static me.mykindos.betterpvp.core.database.jooq.Tables.WORLD_LOGS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.WORLD_LOGS_METADATA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Logs and history past their retention are purged in batches, one server at a time")
class DataRetentionTest {

    private static final long NOW = System.currentTimeMillis();
    private static final int REALM = 3;
    private static final AtomicLong IDS = new AtomicLong();

    private Realm originalRealm;
    private Database database;
    private DataRetention retention;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(REALM, new Server(REALM, "retention"), new Season(REALM, "test", LocalDate.now())));
        database = TestPostgres.create(null, "retention");
        final TypedConfig<RetentionConfig> config = mock(TypedConfig.class);
        // Batches of two, so a handful of rows takes several batches
        when(config.get()).thenReturn(new RetentionConfig(7, 7, 90, 30, 2, 0));
        retention = new DataRetention(database, config);
    }

    @AfterEach
    void tearDown() {
        Core.setCurrentRealm(originalRealm);
        TestPostgres.close(database);
    }

    @Test
    @DisplayName("old world logs go with their metadata, over as many batches as it takes, and recent ones stay")
    void worldLogsGoWithTheirMetadata() {
        for (String table : List.of("world_logs", "world_logs_metadata")) {
            database.getDslContext().execute("CREATE TABLE " + table + "_realm_" + REALM + " PARTITION OF " + table
                    + " FOR VALUES IN (" + REALM + ")");
        }
        for (int i = 0; i < 5; i++) {
            insertWorldLog(NOW - Duration.ofDays(10).toMillis(), "old" + i);
        }
        insertWorldLog(NOW - Duration.ofDays(1).toMillis(), "new");

        assertEquals(5, retention.purgeWorldLogs(NOW - Duration.ofDays(7).toMillis()));

        assertEquals(1, database.getDslContext().fetchCount(WORLD_LOGS));
        assertEquals(Set.of("new"), database.getDslContext().select(WORLD_LOGS_METADATA.META_VALUE)
                .from(WORLD_LOGS_METADATA).fetchSet(WORLD_LOGS_METADATA.META_VALUE));
    }

    @Test
    @DisplayName("a log with no action goes after a week, one with an action after its own cutoff, with its context")
    void logsGoByTheirOwnCutoff() {
        insertLog(REALM, "", NOW - Duration.ofDays(10).toMillis());
        final long recentJoin = insertLog(REALM, "CLAN_JOIN", NOW - Duration.ofDays(10).toMillis());
        insertLog(REALM, "CLAN_JOIN", NOW - Duration.ofDays(100).toMillis());
        insertLog(REALM, null, NOW - Duration.ofDays(10).toMillis());
        final long fresh = insertLog(REALM, "", NOW);
        final long elsewhere = insertLog(REALM + 1, "", NOW - Duration.ofDays(100).toMillis());

        retention.purgeLogs(NOW - Duration.ofDays(7).toMillis(), NOW - Duration.ofDays(90).toMillis());

        assertEquals(Set.of(recentJoin, fresh, elsewhere), database.getDslContext().select(LOGS.ID).from(LOGS)
                .fetchSet(LOGS.ID));
        assertEquals(Set.of(recentJoin, fresh, elsewhere), database.getDslContext().select(LOGS_CONTEXT.LOG_ID)
                .from(LOGS_CONTEXT).fetchSet(LOGS_CONTEXT.LOG_ID));
    }

    @Test
    @DisplayName("activity snapshots past their retention go and newer ones stay")
    void activitySnapshotsGo() {
        insertSnapshot(NOW - Duration.ofDays(40).toMillis());
        insertSnapshot(NOW - Duration.ofDays(31).toMillis());
        insertSnapshot(NOW - Duration.ofDays(31).toMillis());
        insertSnapshot(NOW - Duration.ofDays(1).toMillis());

        assertEquals(3, retention.purgeActivitySnapshots(NOW - Duration.ofDays(30).toMillis()));

        assertEquals(1, database.getDslContext().fetchCount(database.getDslContext()
                .selectFrom("player_activity_snapshots")));
    }

    @Test
    @DisplayName("a server finding another already purging a table leaves it alone")
    void anotherServerPurgingIsLeftAlone() throws Exception {
        insertLog(REALM, "", NOW - Duration.ofDays(10).toMillis());

        try (Connection other = database.getConnection().getDataSource().getConnection();
             Statement statement = other.createStatement()) {
            other.setAutoCommit(false);
            statement.execute("SELECT pg_advisory_xact_lock(hashtext('retention.logs'), " + REALM + ")");

            assertEquals(0, retention.purgeLogs(NOW, NOW));
            assertEquals(1, database.getDslContext().fetchCount(LOGS));
            other.rollback();
        }

        assertEquals(1, retention.purgeLogs(NOW, NOW));
    }

    @Test
    @DisplayName("the hourly run purges every table, using the configured retention")
    void theHourlyRunPurgesEverything() {
        insertLog(REALM, "", NOW - Duration.ofDays(10).toMillis());
        insertSnapshot(NOW - Duration.ofDays(40).toMillis());

        retention.purgeAll();

        assertEquals(0, database.getDslContext().fetchCount(LOGS));
        assertEquals(0, database.getDslContext().fetchCount(database.getDslContext()
                .selectFrom("player_activity_snapshots")));
    }

    private void insertWorldLog(long time, String name) {
        final long id = IDS.incrementAndGet();
        database.getDslContext().insertInto(WORLD_LOGS)
                .set(WORLD_LOGS.ID, id)
                .set(WORLD_LOGS.REALM, REALM)
                .set(WORLD_LOGS.WORLD, "overworld")
                .set(WORLD_LOGS.BLOCK_X, 1)
                .set(WORLD_LOGS.BLOCK_Y, 2)
                .set(WORLD_LOGS.BLOCK_Z, 3)
                .set(WORLD_LOGS.ACTION, "BLOCK_PLACE")
                .set(WORLD_LOGS.MATERIAL, "STONE")
                .set(WORLD_LOGS.TIME, time)
                .execute();
        for (String key : List.of("PlayerName", "Source")) {
            database.getDslContext().insertInto(WORLD_LOGS_METADATA)
                    .set(WORLD_LOGS_METADATA.LOG_ID, id)
                    .set(WORLD_LOGS_METADATA.REALM, REALM)
                    .set(WORLD_LOGS_METADATA.META_KEY, key)
                    .set(WORLD_LOGS_METADATA.META_VALUE, name)
                    .execute();
        }
    }

    private long insertLog(int realm, String action, long time) {
        final long id = IDS.incrementAndGet();
        database.getDslContext().insertInto(LOGS)
                .set(LOGS.ID, id)
                .set(LOGS.REALM, realm)
                .set(LOGS.LEVEL, "INFO")
                .set(LOGS.ACTION, action)
                .set(LOGS.MESSAGE, "message")
                .set(LOGS.LOG_TIME, time)
                .execute();
        database.getDslContext().insertInto(LOGS_CONTEXT)
                .set(LOGS_CONTEXT.LOG_ID, id)
                .set(LOGS_CONTEXT.REALM, realm)
                .set(LOGS_CONTEXT.CONTEXT, "Client")
                .set(LOGS_CONTEXT.VALUE, "someone")
                .execute();
        return id;
    }

    private void insertSnapshot(long recordedAt) {
        database.getDslContext().execute("INSERT INTO player_activity_snapshots (world, chunk_x, chunk_z, heat_value,"
                + " peak_heat, recorded_at) VALUES ('world', 0, 0, 1, 1, ?)", recordedAt);
    }
}
