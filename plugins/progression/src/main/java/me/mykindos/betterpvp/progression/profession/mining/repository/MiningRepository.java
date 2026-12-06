package me.mykindos.betterpvp.progression.profession.mining.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.stats.sort.TemporalSort;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.profession.DailyTotals;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;
import org.jooq.BatchBindStep;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.SortedMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import static me.mykindos.betterpvp.progression.database.jooq.Tables.PROGRESSION_MINING_DAILY;

/** How many of each block players mined, kept as totals per UTC day. */
@CustomLog
@Singleton
public class MiningRepository {

    private static final int TOP = 10;

    private final Database database;
    /** Blocks not yet written, summed per player-day and block. */
    private final Map<Row, Long> pending = new ConcurrentHashMap<>();

    @Inject
    public MiningRepository(Database database, Progression progression) {
        this.database = database;

        UtilServer.runTaskTimer(progression, () -> saveMinedBlocks(true), 600L, 600L);
    }

    /** Adds a mined block to its player's UTC day, written on the next flush. */
    public void saveMinedBlock(@NotNull Client client, @NotNull Material material, @NotNull Instant minedAt) {
        pending.merge(new Row(DailyTotals.Key.of(client.getId(), season(), minedAt), material.name()), 1L, Long::sum);
    }

    /**
     * Writes the waiting blocks as one upsert row per player-day and block.
     *
     * @return How many rows it wrote.
     */
    public int saveMinedBlocks(boolean async) {
        final SortedMap<Row, Long> rows = DailyTotals.drain(pending);
        if (rows.isEmpty()) {
            return 0;
        }

        if (async) {
            database.getAsyncDslContext().executeAsyncVoid(ctx -> write(ctx, rows)).exceptionally(ex -> {
                log.error("Failed to save mined blocks", ex).submit();
                return null;
            });
        } else {
            write(database.getDslContext(), rows);
        }
        return rows.size();
    }

    private static void write(DSLContext ctx, SortedMap<Row, Long> rows) {
        final var d = PROGRESSION_MINING_DAILY;
        final BatchBindStep batch = ctx.batch(ctx.insertInto(d, d.CLIENT, d.SEASON, d.DAY, d.MATERIAL, d.AMOUNT)
                .values((Long) null, null, null, null, null)
                .onConflict(d.CLIENT, d.SEASON, d.DAY, d.MATERIAL)
                .doUpdate()
                .set(d.AMOUNT, d.AMOUNT.plus(DSL.excluded(d.AMOUNT))));
        rows.forEach((row, amount) -> batch.bind(row.day().client(), row.day().season(), row.day().day(), row.material(), amount));
        batch.execute();
    }

    /** How many of {@code ores} {@code player} mined this season in the window. */
    public CompletableFuture<Long> getOresMined(UUID player, Collection<Material> ores, TemporalSort window) {
        final Condition rows = materialIn(ores);
        return database.getAsyncDslContext().executeAsync(ctx -> DailyTotals.total(ctx, PROGRESSION_MINING_DAILY,
                PROGRESSION_MINING_DAILY.AMOUNT, rows, player, season(), window)
        ).exceptionally(ex -> {
            log.error("Error fetching ores mined for {}", player, ex).submit();
            return 0L;
        });
    }

    /** The players who mined the most of {@code ores} this season in the window. */
    public CompletableFuture<HashMap<UUID, Long>> getTopOresMined(Collection<Material> ores, TemporalSort window) {
        final Condition rows = materialIn(ores);
        return database.getAsyncDslContext().executeAsync(ctx -> DailyTotals.top(ctx, PROGRESSION_MINING_DAILY,
                PROGRESSION_MINING_DAILY.AMOUNT, rows, season(), window, TOP)
        ).exceptionally(ex -> {
            log.error("Error fetching mining leaderboard data", ex).submit();
            return new HashMap<>();
        });
    }

    private static Condition materialIn(Collection<Material> ores) {
        return PROGRESSION_MINING_DAILY.MATERIAL.in(ores.stream().map(Material::name).toList());
    }

    private static int season() {
        return Core.getCurrentRealm().getSeason().getId();
    }

    /** One player's UTC day of one block. */
    private record Row(@NotNull DailyTotals.Key day, @NotNull String material) implements Comparable<Row> {

        private static final Comparator<Row> ORDER = Comparator.comparing(Row::day).thenComparing(Row::material);

        @Override
        public int compareTo(@NotNull Row other) {
            return ORDER.compare(this, other);
        }
    }

}
