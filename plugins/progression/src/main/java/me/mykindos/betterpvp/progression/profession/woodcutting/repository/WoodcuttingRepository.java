package me.mykindos.betterpvp.progression.profession.woodcutting.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.stats.sort.TemporalSort;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.profession.DailyTotals;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jooq.BatchBindStep;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.SortedMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import static me.mykindos.betterpvp.progression.database.jooq.Tables.PROGRESSION_WOODCUTTING_DAILY;

/** How many logs each player chopped, kept as totals per UTC day. */
@CustomLog
@Singleton
public class WoodcuttingRepository {

    private static final int TOP = 10;

    private final Database database;
    private final ClientManager clientManager;
    /** Logs not yet written, summed per player-day. */
    private final Map<DailyTotals.Key, Long> pending = new ConcurrentHashMap<>();

    @Inject
    public WoodcuttingRepository(Database database, ClientManager clientManager, Progression progression) {
        this.database = database;
        this.clientManager = clientManager;

        UtilServer.runTaskTimer(progression, () -> processQueuedChoppedLogs(true), 600L, 600L);
    }

    /**
     * Writes the waiting logs as one upsert row per player-day.
     *
     * @return How many player-days it wrote.
     */
    public int processQueuedChoppedLogs(boolean async) {
        final SortedMap<DailyTotals.Key, Long> rows = DailyTotals.drain(pending);
        if (rows.isEmpty()) {
            return 0;
        }

        if (async) {
            database.getAsyncDslContext().executeAsyncVoid(ctx -> write(ctx, rows)).exceptionally(ex -> {
                log.error("Failed to save chopped logs", ex).submit();
                return null;
            });
        } else {
            write(database.getDslContext(), rows);
        }
        return rows.size();
    }

    private static void write(DSLContext ctx, SortedMap<DailyTotals.Key, Long> rows) {
        final var d = PROGRESSION_WOODCUTTING_DAILY;
        final BatchBindStep batch = ctx.batch(ctx.insertInto(d, d.CLIENT, d.SEASON, d.DAY, d.LOGS)
                .values((Long) null, null, null, null)
                .onConflict(d.CLIENT, d.SEASON, d.DAY)
                .doUpdate()
                .set(d.LOGS, d.LOGS.plus(DSL.excluded(d.LOGS))));
        rows.forEach((key, logs) -> batch.bind(key.client(), key.season(), key.day(), logs));
        batch.execute();
    }

    public void saveChoppedLog(Player player, int amount) {
        final Client client = clientManager.search().online(player);
        if (client == null) return;
        saveChoppedLog(client, amount, Instant.now());
    }

    /** Adds chopped logs to the player's UTC day, written on the next flush. */
    public void saveChoppedLog(@NotNull Client client, int amount, @NotNull Instant choppedAt) {
        pending.merge(DailyTotals.Key.of(client.getId(), season(), choppedAt), (long) amount, Long::sum);
    }

    /** The logs {@code player} chopped this season in the window. */
    public CompletableFuture<Long> getLogsChopped(UUID player, TemporalSort window) {
        return database.getAsyncDslContext().executeAsync(ctx -> DailyTotals.total(ctx, PROGRESSION_WOODCUTTING_DAILY,
                PROGRESSION_WOODCUTTING_DAILY.LOGS, player, season(), window)
        ).exceptionally(ex -> {
            log.error("Error fetching chopped logs for {}", player, ex).submit();
            return 0L;
        });
    }

    /** The players who chopped the most logs this season in the window. */
    public CompletableFuture<HashMap<UUID, Long>> getTopLogsChoppedByCount(TemporalSort window) {
        return database.getAsyncDslContext().executeAsync(ctx -> DailyTotals.top(ctx, PROGRESSION_WOODCUTTING_DAILY,
                PROGRESSION_WOODCUTTING_DAILY.LOGS, season(), window, TOP)
        ).exceptionally(ex -> {
            log.error("Error fetching woodcutting leaderboard data", ex).submit();
            return new HashMap<>();
        });
    }

    private static int season() {
        return Core.getCurrentRealm().getSeason().getId();
    }

}
