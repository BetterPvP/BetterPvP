package me.mykindos.betterpvp.progression.profession;

import me.mykindos.betterpvp.core.stats.sort.TemporalSort;
import org.jetbrains.annotations.NotNull;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;

import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENTS;

/**
 * Fishing, woodcutting and mining keep rows of totals per player, season and UTC day, in tables keyed by (client,
 * season, day) first. Their windows are calendar ones, summed over those rows.
 */
public final class DailyTotals {

    private DailyTotals() {
    }

    /** One player's UTC day of a season. */
    public record Key(long client, int season, @NotNull LocalDate day) implements Comparable<Key> {

        private static final Comparator<Key> ORDER = Comparator.comparingLong(Key::client)
                .thenComparingInt(Key::season)
                .thenComparing(Key::day);

        public static Key of(long client, int season, @NotNull Instant at) {
            return new Key(client, season, LocalDate.ofInstant(at, ZoneOffset.UTC));
        }

        @Override
        public int compareTo(@NotNull Key other) {
            return ORDER.compare(this, other);
        }
    }

    /**
     * Takes everything waiting in {@code pending}, in key order so concurrent flushes lock rows in the same order.
     * Anything added meanwhile waits for the next drain.
     */
    public static <K extends Comparable<K>, V> SortedMap<K, V> drain(@NotNull Map<K, V> pending) {
        final SortedMap<K, V> rows = new TreeMap<>();
        for (K key : pending.keySet()) {
            final V value = pending.remove(key);
            if (value != null) {
                rows.put(key, value);
            }
        }
        return rows;
    }

    /** The rows of {@code table} that {@code window} counts this season, from today in UTC. */
    public static Condition within(@NotNull Table<?> table, int season, @NotNull TemporalSort window) {
        final LocalDate firstDay = window.firstDay(LocalDate.now(ZoneOffset.UTC));
        final Condition inSeason = table.field("season", Integer.class).eq(season);
        return firstDay == null ? inSeason : inSeason.and(table.field("day", LocalDate.class).ge(firstDay));
    }

    /** The {@code limit} players with the largest sum of {@code amount} in the window. */
    public static HashMap<UUID, Long> top(@NotNull DSLContext ctx, @NotNull Table<?> table, @NotNull Field<? extends Number> amount,
                                          int season, @NotNull TemporalSort window, int limit) {
        return top(ctx, table, amount, DSL.noCondition(), season, window, limit);
    }

    /** The {@code limit} players with the largest sum of {@code amount} over the rows {@code rows} picks in the window. */
    public static HashMap<UUID, Long> top(@NotNull DSLContext ctx, @NotNull Table<?> table, @NotNull Field<? extends Number> amount,
                                          @NotNull Condition rows, int season, @NotNull TemporalSort window, int limit) {
        final Field<Long> total = DSL.sum(amount).cast(SQLDataType.BIGINT);
        final HashMap<UUID, Long> leaderboard = new HashMap<>();
        ctx.select(CLIENTS.UUID, total)
                .from(table)
                .join(CLIENTS).on(CLIENTS.ID.eq(table.field("client", Long.class)))
                .where(within(table, season, window))
                .and(rows)
                .groupBy(CLIENTS.UUID)
                .orderBy(total.desc())
                .limit(limit)
                .forEach(row -> leaderboard.put(UUID.fromString(row.value1()), row.value2()));
        return leaderboard;
    }

    /** {@code player}'s sum of {@code amount} in the window, or 0. */
    public static long total(@NotNull DSLContext ctx, @NotNull Table<?> table, @NotNull Field<? extends Number> amount,
                             @NotNull UUID player, int season, @NotNull TemporalSort window) {
        return total(ctx, table, amount, DSL.noCondition(), player, season, window);
    }

    /** {@code player}'s sum of {@code amount} over the rows {@code rows} picks in the window, or 0. */
    public static long total(@NotNull DSLContext ctx, @NotNull Table<?> table, @NotNull Field<? extends Number> amount,
                             @NotNull Condition rows, @NotNull UUID player, int season, @NotNull TemporalSort window) {
        final Long total = ctx.select(DSL.sum(amount).cast(SQLDataType.BIGINT))
                .from(table)
                .join(CLIENTS).on(CLIENTS.ID.eq(table.field("client", Long.class)))
                .where(CLIENTS.UUID.eq(player.toString()))
                .and(within(table, season, window))
                .and(rows)
                .fetchOne(0, Long.class);
        return total == null ? 0L : total;
    }
}
