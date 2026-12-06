package me.mykindos.betterpvp.core.stats.sort;

import lombok.Getter;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

/**
 * Calendar windows for leaderboards: today, this week (from Monday), this month and the whole season.
 */
public enum TemporalSort implements SortType {

    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    SEASONAL("Seasonal");

    @Getter
    private final String name;

    TemporalSort(String name) {
        this.name = name;
    }

    /**
     * @param today The current day.
     * @return The first day this window counts, or null when it counts the whole season.
     */
    public @Nullable LocalDate firstDay(@NotNull LocalDate today) {
        return switch (this) {
            case DAILY -> today;
            case WEEKLY -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTHLY -> today.withDayOfMonth(1);
            case SEASONAL -> null;
        };
    }

    @Override
    public @NotNull Component displayName() {
        return Translations.component("core.leaderboard.sort." + name().toLowerCase(Locale.ROOT));
    }
}
