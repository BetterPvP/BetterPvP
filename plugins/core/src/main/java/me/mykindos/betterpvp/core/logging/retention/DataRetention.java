package me.mykindos.betterpvp.core.logging.retention;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.logging.item.ItemEventPartitions;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;

import java.time.YearMonth;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiFunction;

/**
 * Deletes logs and history past their retention, a small batch at a time with a pause between batches, until nothing
 * past the cutoff is left.
 * <p>
 * Every server of a realm runs this, but each batch first takes a transaction-scoped advisory lock for its table and
 * realm. A server that can't get it stops, since another one is already purging, so only one does the work. Runs that
 * do overlap only delete the same old rows, so they're harmless.
 */
@Singleton
@CustomLog
public class DataRetention {

    /** What {@link #purge} returns for a batch when another server holds the lock. */
    private static final int LOCKED = -1;
    /** How many months after the current one have an item trail partition ready. */
    static final int ITEM_EVENT_MONTHS_AHEAD = 2;

    private final Database database;
    private final TypedConfig<RetentionConfig> config;
    private final AtomicBoolean running = new AtomicBoolean();
    private volatile boolean stopped;

    @Inject
    DataRetention(Database database, TypedConfig<RetentionConfig> config) {
        this.database = database;
        this.config = config;
    }

    @UpdateEvent(delay = 60 * 60 * 1000, isAsync = true)
    public void purgeAll() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        stopped = false;
        try {
            final RetentionConfig settings = config.get();
            final long now = System.currentTimeMillis();
            // On its own, since the trail can't be written without next month's partition
            try {
                maintainItemEvents(ItemEventPartitions.currentMonth(), settings.getItemEventMonths());
            } catch (Exception ex) {
                log.error("Failed to keep the item trail's partitions", ex).submit();
            }
            purgeWorldLogs(now - TimeUnit.DAYS.toMillis(settings.getWorldLogDays()));
            purgeLogs(now - TimeUnit.DAYS.toMillis(settings.getLogDays()),
                    now - TimeUnit.DAYS.toMillis(settings.getActionLogDays()));
            purgeActivitySnapshots(now - TimeUnit.DAYS.toMillis(settings.getActivitySnapshotDays()));
        } catch (Exception ex) {
            log.error("Failed to purge old logs", ex).submit();
        } finally {
            running.set(false);
        }
    }

    /** Stops a purge in progress after its current batch, for shutdown. */
    public void stop() {
        stopped = true;
    }

    /**
     * Deletes this realm's world logs from at or before {@code cutoff}, and their metadata in the same statement, so a
     * log never leaves metadata behind.
     */
    public int purgeWorldLogs(long cutoff) {
        final int realm = Core.getCurrentRealm().getId();
        return purge("world_logs", realm, (ctx, batch) -> count(ctx, """
                WITH doomed AS (
                    DELETE FROM world_logs
                    WHERE realm = {0} AND id IN (SELECT id FROM world_logs WHERE realm = {0} AND time <= {1} LIMIT {2})
                    RETURNING id
                ), metadata AS (
                    DELETE FROM world_logs_metadata m USING doomed d WHERE m.realm = {0} AND m.log_id = d.id
                )
                SELECT count(*) FROM doomed""", realm, cutoff, batch));
    }

    /**
     * Deletes this realm's logs from at or before {@code cutoff}, keeping those with an action until {@code
     * actionCutoff}. Their context goes with them through its cascading key.
     */
    public int purgeLogs(long cutoff, long actionCutoff) {
        final int realm = Core.getCurrentRealm().getId();
        return purge("logs", realm, (ctx, batch) -> count(ctx, """
                WITH doomed AS (
                    DELETE FROM logs WHERE id IN (
                        SELECT id FROM logs
                        WHERE realm = {0} AND log_time <= {1}
                          AND (action IS NULL OR action = '' OR log_time <= {2})
                        LIMIT {3})
                    RETURNING id
                )
                SELECT count(*) FROM doomed""", realm, cutoff, Math.min(cutoff, actionCutoff), batch));
    }

    /** Deletes activity snapshots from at or before {@code cutoff}. They aren't kept per realm, so neither is the lock. */
    public int purgeActivitySnapshots(long cutoff) {
        return purge("player_activity_snapshots", 0, (ctx, batch) -> count(ctx, """
                WITH doomed AS (
                    DELETE FROM player_activity_snapshots
                    WHERE id IN (SELECT id FROM player_activity_snapshots WHERE recorded_at <= {0} LIMIT {1})
                    RETURNING id
                )
                SELECT count(*) FROM doomed""", cutoff, batch));
    }

    /**
     * Makes sure the item trail has a partition for {@code current} and the {@value #ITEM_EVENT_MONTHS_AHEAD} months
     * after it, and drops every partition from before {@code monthsKept} months ago. Dropping a month is instant and
     * leaves nothing to vacuum. Every realm shares the table, so so does the lock.
     *
     * @return how many months were dropped
     */
    public int maintainItemEvents(YearMonth current, int monthsKept) {
        final YearMonth oldestKept = current.minusMonths(Math.max(0, monthsKept));
        final int dropped = database.getDslContext().transactionResult(configuration -> {
            final DSLContext ctx = DSL.using(configuration);
            final Boolean locked = ctx.fetchValue(DSL.field("pg_try_advisory_xact_lock(hashtext({0}), {1})",
                    Boolean.class, DSL.val("retention.item_events"), DSL.val(0)));
            if (!Boolean.TRUE.equals(locked)) {
                return LOCKED;
            }
            // Creating or dropping a partition locks the whole table, and inserts queue behind it, so don't wait long
            ctx.execute("SET LOCAL lock_timeout = '5s'");
            final List<YearMonth> existing = ItemEventPartitions.existing(ctx);
            for (int ahead = 0; ahead <= ITEM_EVENT_MONTHS_AHEAD; ahead++) {
                if (!existing.contains(current.plusMonths(ahead))) {
                    ItemEventPartitions.create(ctx, current.plusMonths(ahead));
                }
            }
            int count = 0;
            for (YearMonth month : existing) {
                if (month.isBefore(oldestKept)) {
                    ItemEventPartitions.drop(ctx, month);
                    count++;
                }
            }
            return count;
        });
        if (dropped == LOCKED) {
            log.info("Another server is keeping the item trail's partitions, leaving it to them").submit();
            return 0;
        }
        if (dropped > 0) {
            log.info("Dropped {} months of the item trail, from before {}", dropped, oldestKept).submit();
        }
        return dropped;
    }

    private int purge(String table, int realm, BiFunction<DSLContext, Integer, Integer> batch) {
        int total = 0;
        while (!stopped) {
            final RetentionConfig settings = config.get();
            final int size = Math.max(1, settings.getBatchSize());
            final int deleted = database.getDslContext().transactionResult(configuration -> {
                final DSLContext ctx = DSL.using(configuration);
                final Boolean locked = ctx.fetchValue(DSL.field("pg_try_advisory_xact_lock(hashtext({0}), {1})",
                        Boolean.class, DSL.val("retention." + table), DSL.val(realm)));
                return Boolean.TRUE.equals(locked) ? batch.apply(ctx, size) : LOCKED;
            });
            if (deleted == LOCKED) {
                log.info("Another server is purging {}, leaving it to them", table).submit();
                break;
            }
            total += deleted;
            if (deleted < size) {
                break;
            }
            pause(settings.getPauseMillis());
        }
        if (total > 0) {
            log.info("Purged {} old rows from {}", total, table).submit();
        }
        return total;
    }

    private static int count(DSLContext ctx, String sql, Object... values) {
        final Object[] parts = new Object[values.length];
        for (int i = 0; i < values.length; i++) {
            parts[i] = DSL.val(values[i]);
        }
        final Long count = ctx.resultQuery(sql, parts).fetchOne(0, Long.class);
        return count == null ? 0 : count.intValue();
    }

    private void pause(int millis) {
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            stopped = true;
        }
    }

}
