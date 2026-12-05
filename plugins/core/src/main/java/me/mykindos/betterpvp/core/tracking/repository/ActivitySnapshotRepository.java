package me.mykindos.betterpvp.core.tracking.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.tracking.ActivitySnapshot;
import org.jooq.BatchBindStep;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;


@Singleton
@CustomLog
public class ActivitySnapshotRepository {

    private final Database database;

    @Inject
    ActivitySnapshotRepository(Database database) {
        this.database = database;
    }

    /**
     * Persists all entries in the snapshot as a single batched INSERT.
     * Intended to be called from an async thread — the snapshot is immutable.
     */
    public void persist(ActivitySnapshot snapshot) {
        if (snapshot.entries().isEmpty()) return;

        // One bound statement, which the driver sends as multi-row inserts
        final DSLContext ctx = database.getDslContext();
        final BatchBindStep batch = ctx.batch(ctx.insertInto(DSL.table("player_activity_snapshots"),
                        DSL.field("world", SQLDataType.VARCHAR),
                        DSL.field("chunk_x", SQLDataType.INTEGER),
                        DSL.field("chunk_z", SQLDataType.INTEGER),
                        DSL.field("heat_value", SQLDataType.DOUBLE),
                        DSL.field("peak_heat", SQLDataType.DOUBLE),
                        DSL.field("combat_events", SQLDataType.INTEGER),
                        DSL.field("current_players", SQLDataType.INTEGER),
                        DSL.field("recorded_at", SQLDataType.BIGINT))
                .values((String) null, null, null, null, null, null, null, null));
        for (ActivitySnapshot.Entry entry : snapshot.entries()) {
            batch.bind(entry.key().world(), entry.key().chunkX(), entry.key().chunkZ(), entry.heatValue(),
                    entry.peakHeat(), entry.combatEvents(), entry.currentPlayers(), snapshot.timestamp());
        }
        batch.execute();
        log.info("Persisted {} activity snapshot entries at t={}", snapshot.entries().size(), snapshot.timestamp()).submit();
    }

}
