package me.mykindos.betterpvp.core.logging.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.logging.CachedLog;
import me.mykindos.betterpvp.core.logging.item.ItemAction;
import me.mykindos.betterpvp.core.logging.item.ItemEventRepository;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.jooq.CommonTableExpression;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import static me.mykindos.betterpvp.core.database.jooq.Tables.GET_LOG_MESSAGES_BY_CONTEXT_AND_ACTION;
import static me.mykindos.betterpvp.core.database.jooq.Tables.GET_LOG_MESSAGES_BY_CONTEXT_AND_VALUE;

@Singleton
@CustomLog
public class LogRepository {

    private final Database database;
    private final Core core;
    private final ItemEventRepository itemEvents;

    @Inject
    LogRepository(Database database, Core core, ItemEventRepository itemEvents) {
        this.database = database;
        this.core = core;
        this.itemEvents = itemEvents;
    }

    /** Runs {@code task} off the main thread, where reading logs belongs. */
    public void runAsync(Runnable task) {
        UtilServer.runTaskAsync(core, task);
    }

    /** Runs {@code task} on the main thread, where log menus are built. */
    public void runSync(Runnable task) {
        UtilServer.runTask(core, task);
    }

    public List<CachedLog> getLogsWithContext(String key, String value) {
        return getLogsWithContextAndAction(key, value, null);
    }

    /**
     * Logs whose {@code key} is {@code value}, newest first, narrowed to actions starting with {@code actionFilter}.
     * The item trail moved to {@code item_events}, so asking for {@link ItemAction#PREFIX} reads it from there.
     */
    public List<CachedLog> getLogsWithContextAndAction(String key, String value, @Nullable String actionFilter) {
        if (ItemAction.PREFIX.equals(actionFilter)) {
            return new ArrayList<>(itemEvents.trail(key, value));
        }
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
