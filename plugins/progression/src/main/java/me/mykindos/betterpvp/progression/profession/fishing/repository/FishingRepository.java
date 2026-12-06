package me.mykindos.betterpvp.progression.profession.fishing.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.stats.sort.TemporalSort;
import me.mykindos.betterpvp.progression.profession.DailyTotals;
import me.mykindos.betterpvp.progression.profession.fishing.data.CaughtFish;
import me.mykindos.betterpvp.progression.profession.fishing.fish.Fish;
import org.jetbrains.annotations.NotNull;
import org.jooq.BatchBindStep;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.SortedMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENTS;
import static me.mykindos.betterpvp.progression.database.jooq.Tables.PROGRESSION_FISHING_DAILY;

/** Each player's catches, kept as totals per UTC day: how many, their weight, and the biggest fish with its type. */
@CustomLog
@Singleton
public class FishingRepository {

    private static final int TOP = 10;

    private final Database database;
    /** Catches not yet written, summed per player-day. */
    private final Map<DailyTotals.Key, Day> pending = new ConcurrentHashMap<>();

    @Inject
    public FishingRepository(Database database) {
        this.database = database;
    }

    public void saveFish(Client client, Fish fish) {
        saveFish(client, fish, Instant.now());
    }

    /** Adds a catch to its player's UTC day, written on the next flush. */
    public void saveFish(@NotNull Client client, @NotNull Fish fish, @NotNull Instant caughtAt) {
        pending.merge(DailyTotals.Key.of(client.getId(), season(), caughtAt),
                new Day(1, fish.getWeight(), fish.getWeight(), fish.getTypeName()), Day::plus);
    }

    /**
     * Writes the waiting catches as one upsert row per player-day.
     *
     * @return How many player-days it wrote.
     */
    public int saveAllFish(boolean async) {
        final SortedMap<DailyTotals.Key, Day> rows = DailyTotals.drain(pending);
        if (rows.isEmpty()) {
            return 0;
        }

        if (async) {
            database.getAsyncDslContext().executeAsyncVoid(ctx -> write(ctx, rows)).exceptionally(e -> {
                log.error("Failed to save fishing data", e).submit();
                return null;
            });
        } else {
            write(database.getDslContext(), rows);
        }
        return rows.size();
    }

    private static void write(DSLContext ctx, SortedMap<DailyTotals.Key, Day> rows) {
        final var d = PROGRESSION_FISHING_DAILY;
        final BatchBindStep batch = ctx.batch(ctx.insertInto(d, d.CLIENT, d.SEASON, d.DAY, d.FISH_COUNT, d.TOTAL_WEIGHT,
                        d.BIGGEST_WEIGHT, d.BIGGEST_TYPE)
                .values((Long) null, null, null, null, null, null, null)
                .onConflict(d.CLIENT, d.SEASON, d.DAY)
                .doUpdate()
                .set(d.FISH_COUNT, d.FISH_COUNT.plus(DSL.excluded(d.FISH_COUNT)))
                .set(d.TOTAL_WEIGHT, d.TOTAL_WEIGHT.plus(DSL.excluded(d.TOTAL_WEIGHT)))
                // Every SET reads the row as it was, so this compares with the old biggest
                .set(d.BIGGEST_TYPE, DSL.when(DSL.excluded(d.BIGGEST_WEIGHT).gt(d.BIGGEST_WEIGHT), DSL.excluded(d.BIGGEST_TYPE))
                        .otherwise(d.BIGGEST_TYPE))
                .set(d.BIGGEST_WEIGHT, DSL.greatest(d.BIGGEST_WEIGHT, DSL.excluded(d.BIGGEST_WEIGHT))));
        rows.forEach((key, day) -> batch.bind(key.client(), key.season(), key.day(), day.count(), day.weight(),
                day.biggestWeight(), day.biggestType()));
        batch.execute();
    }

    public CompletableFuture<Long> getFishCaught(UUID player, TemporalSort window) {
        return total(PROGRESSION_FISHING_DAILY.FISH_COUNT, player, window);
    }

    public CompletableFuture<Long> getWeightCaught(UUID player, TemporalSort window) {
        return total(PROGRESSION_FISHING_DAILY.TOTAL_WEIGHT, player, window);
    }

    /** The biggest of {@code player}'s days in the window, or null when they caught nothing. */
    public CompletableFuture<CaughtFish> getBiggestFishForGamer(UUID player, TemporalSort window) {
        final var d = PROGRESSION_FISHING_DAILY;
        return database.getAsyncDslContext().executeAsync(ctx -> ctx.select(d.BIGGEST_TYPE, d.BIGGEST_WEIGHT)
                .from(d)
                .join(CLIENTS).on(CLIENTS.ID.eq(d.CLIENT))
                .where(CLIENTS.UUID.eq(player.toString()))
                .and(DailyTotals.within(d, season(), window))
                .orderBy(d.BIGGEST_WEIGHT.desc())
                .limit(1)
                .fetchOptional(row -> new CaughtFish(player, row.value1(), row.value2()))
                .orElse(null)
        ).exceptionally(ex -> {
            log.error("Failed to fetch biggest catch for {}", player, ex).submit();
            return null;
        });
    }

    /** The biggest fish of the window, one per player-day, keyed by a random id as a player can hold several. */
    public CompletableFuture<HashMap<UUID, CaughtFish>> getBiggestFishOverall(TemporalSort window) {
        final var d = PROGRESSION_FISHING_DAILY;
        return database.getAsyncDslContext().executeAsync(ctx -> {
            final HashMap<UUID, CaughtFish> leaderboard = new HashMap<>();
            ctx.select(CLIENTS.UUID, d.BIGGEST_TYPE, d.BIGGEST_WEIGHT)
                    .from(d)
                    .join(CLIENTS).on(CLIENTS.ID.eq(d.CLIENT))
                    .where(DailyTotals.within(d, season(), window))
                    .orderBy(d.BIGGEST_WEIGHT.desc())
                    .limit(TOP)
                    .forEach(row -> leaderboard.put(UUID.randomUUID(),
                            new CaughtFish(UUID.fromString(row.value1()), row.value2(), row.value3())));
            return leaderboard;
        }).exceptionally(ex -> {
            log.error("Error fetching fishing leaderboard data", ex).submit();
            return new HashMap<>();
        });
    }

    public CompletableFuture<HashMap<UUID, Long>> getTopFishCaughtCount(TemporalSort window) {
        return top(PROGRESSION_FISHING_DAILY.FISH_COUNT, window);
    }

    public CompletableFuture<HashMap<UUID, Long>> getTopFishWeightSum(TemporalSort window) {
        return top(PROGRESSION_FISHING_DAILY.TOTAL_WEIGHT, window);
    }

    private CompletableFuture<HashMap<UUID, Long>> top(Field<? extends Number> amount, TemporalSort window) {
        return database.getAsyncDslContext().executeAsync(ctx ->
                DailyTotals.top(ctx, PROGRESSION_FISHING_DAILY, amount, season(), window, TOP)
        ).exceptionally(ex -> {
            log.error("Error fetching fishing leaderboard data", ex).submit();
            return new HashMap<>();
        });
    }

    private CompletableFuture<Long> total(Field<? extends Number> amount, UUID player, TemporalSort window) {
        return database.getAsyncDslContext().executeAsync(ctx ->
                DailyTotals.total(ctx, PROGRESSION_FISHING_DAILY, amount, player, season(), window)
        ).exceptionally(ex -> {
            log.error("Error fetching fishing data for {}", player, ex).submit();
            return 0L;
        });
    }

    private static int season() {
        return Core.getCurrentRealm().getSeason().getId();
    }

    /** A player-day's catches so far. */
    private record Day(int count, long weight, int biggestWeight, String biggestType) {

        Day plus(Day other) {
            final Day bigger = other.biggestWeight > biggestWeight ? other : this;
            return new Day(count + other.count, weight + other.weight, bigger.biggestWeight, bigger.biggestType);
        }
    }

}
