package me.mykindos.betterpvp.core.logging.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.logging.CachedLog;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.jooq.CommonTableExpression;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Record2;
import org.jooq.Result;
import org.jooq.impl.DSL;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

import static me.mykindos.betterpvp.core.database.jooq.Tables.GET_LOG_MESSAGES_BY_CONTEXT_AND_ACTION;
import static me.mykindos.betterpvp.core.database.jooq.Tables.GET_LOG_MESSAGES_BY_CONTEXT_AND_VALUE;
import static me.mykindos.betterpvp.core.database.jooq.Tables.LOGS_CONTEXT;

@Singleton
@CustomLog
public class LogRepository {

    private final Database database;
    private final Core core;

    @Inject
    LogRepository(Database database, Core core) {
        this.database = database;
        this.core = core;
    }

    /** Runs {@code task} off the main thread, where reading logs belongs. */
    public void runAsync(Runnable task) {
        UtilServer.runTaskAsync(core, task);
    }

    /** Runs {@code task} on the main thread, where log menus are built. */
    public void runSync(Runnable task) {
        UtilServer.runTask(core, task);
    }

    /**
     * The item ids in this realm's item logs that contain {@code part}, case ignored, most recently logged first.
     * Each comes with the item's name from that latest log, if it recorded one. Blocks: call it off the main thread.
     * Ids are logged as {@link java.util.UUID#toString()} writes them, in lower case, so the part is lowered to match:
     * a plain {@code LIKE} reads the item logs about four times faster than {@code ILIKE}.
     */
    public List<ItemMatch> findItems(String part, int limit) {
        final Field<String> id = LOGS_CONTEXT.VALUE.as("id");
        final Field<Long> lastLog = DSL.max(LOGS_CONTEXT.LOG_ID).as("last_log");
        final CommonTableExpression<Record2<String, Long>> matches = DSL.name("matches").as(DSL
                .select(id, lastLog)
                .from(LOGS_CONTEXT)
                .where(LOGS_CONTEXT.CONTEXT.eq(LogContext.ITEM))
                .and(LOGS_CONTEXT.REALM.eq(Core.getCurrentRealm().getId()))
                .and(LOGS_CONTEXT.VALUE.contains(part.toLowerCase(Locale.ROOT)))
                .groupBy(LOGS_CONTEXT.VALUE)
                .orderBy(DSL.max(LOGS_CONTEXT.LOG_ID).desc())
                .limit(limit));
        final Field<String> matchId = matches.field(id);
        final Field<Long> matchLastLog = matches.field(lastLog);
        final Field<String> name = DSL.field(DSL
                .select(LOGS_CONTEXT.VALUE)
                .from(LOGS_CONTEXT)
                .where(LOGS_CONTEXT.LOG_ID.eq(matchLastLog))
                .and(LOGS_CONTEXT.CONTEXT.eq(LogContext.ITEM_NAME))
                .limit(1));

        return database.getDslContext()
                .with(matches)
                .select(matchId, name)
                .from(matches)
                .orderBy(matchLastLog.desc())
                .fetch(row -> new ItemMatch(row.value1(), row.value2()));
    }

    /**
     * An item found in the logs: its id, and its name if the log recorded one.
     */
    public record ItemMatch(String id, @Nullable String name) {
    }

    public List<CachedLog> getLogsWithContext(String key, String value) {
        return getLogsWithContextAndAction(key, value, null);
    }

    public List<CachedLog> getLogsWithContextAndAction(String key, String value, @Nullable String actionFilter) {
        List<CachedLog> logs = new ArrayList<>();

        try {
            DSLContext ctx = database.getDslContext();
            Result<? extends Record> result;
            if (actionFilter != null) {
                result = GET_LOG_MESSAGES_BY_CONTEXT_AND_ACTION(ctx.configuration(), key, value, actionFilter, Core.getCurrentRealm().getId());
            } else {
                result = GET_LOG_MESSAGES_BY_CONTEXT_AND_VALUE(ctx.configuration(), key, value, Core.getCurrentRealm().getId());
            }

            result.forEach(logRecord -> {
                String message = logRecord.get(0, String.class);
                String action = logRecord.get(1, String.class);
                long timestamp = logRecord.get(2, Long.class);
                String contextRaw = logRecord.get(3, String.class);

                HashMap<String, String> contextMap = new HashMap<>();
                String[] contexts = contextRaw.split("\\|");
                for (String context : contexts) {
                    String[] split = context.split("::");
                    contextMap.put(split[0], split[1]);
                }

                if (action == null) {
                    log.warn("Fetching a log with no action, excluding. {}", contextRaw).submit();
                    return;
                }
                CachedLog log = new CachedLog(message, action, timestamp, contextMap);
                logs.add(log);
            });
        } catch (Exception e) {
            log.error("Error fetching log data", e).submit();
        }

        return logs;
    }
}
