package me.mykindos.betterpvp.clans.protocol;

import lombok.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Map;

/**
 * The clan properties that are counted rather than set: energy, experience and points. Servers send what they added
 * with {@link ClanOp#PROPERTIES_ADD}, never the total they worked out from their own copy, and the service keeps each
 * total inside its bounds.
 */
public final class ClanCounters {

    public static final String ENERGY = "ENERGY";
    public static final String EXPERIENCE = "EXPERIENCE";
    public static final String POINTS = "POINTS";

    /** The energy a clan has before any is stored for it, as a clan reads it. */
    public static final int DEFAULT_ENERGY = 9999;
    public static final int MAX_ENERGY = 100_000;

    /** How often an offline clan's energy drains. {@link ClanOp#ENERGY_DRAIN} names the period by its number. */
    public static final long ENERGY_DRAIN_PERIOD_MILLIS = 5 * 60_000L;
    public static final int DRAIN_PERIODS_PER_HOUR = (int) (60 * 60_000L / ENERGY_DRAIN_PERIOD_MILLIS);
    /** The energy each claimed chunk costs an hour, with at least one chunk counted. */
    public static final int ENERGY_DRAIN_PER_CHUNK_HOUR = 25;

    private static final Map<String, Bounds> BOUNDS = Map.of(
            ENERGY, new Bounds(null, BigDecimal.valueOf(MAX_ENERGY)),
            EXPERIENCE, new Bounds(null, null),
            POINTS, new Bounds(BigDecimal.ZERO, null));

    private ClanCounters() {
    }

    public static boolean isCounter(@NotNull String property) {
        return BOUNDS.containsKey(property);
    }

    /** The lowest total {@code property} may reach, or null when it has none. */
    public static @Nullable BigDecimal min(@NotNull String property) {
        final Bounds bounds = BOUNDS.get(property);
        return bounds == null ? null : bounds.getMin();
    }

    /** The highest total {@code property} may reach, or null when it has none. */
    public static @Nullable BigDecimal max(@NotNull String property) {
        final Bounds bounds = BOUNDS.get(property);
        return bounds == null ? null : bounds.getMax();
    }

    /** The energy one drain period takes from a clan holding {@code territory} chunks. */
    public static int energyDrain(int territory) {
        return Math.max(1, territory) * ENERGY_DRAIN_PER_CHUNK_HOUR / DRAIN_PERIODS_PER_HOUR;
    }

    /** The drain period {@code epochMillis} falls in. */
    public static long drainPeriod(long epochMillis) {
        return epochMillis / ENERGY_DRAIN_PERIOD_MILLIS;
    }

    @Value
    private static class Bounds {
        @Nullable BigDecimal min;
        @Nullable BigDecimal max;
    }
}
