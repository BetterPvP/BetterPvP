package me.mykindos.betterpvp.core.stats.sort;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The windows are calendar ones: today, this week from Monday, this month, and the whole season. */
class TemporalSortTest {

    @Test
    void eachWindowStartsOnItsCalendarDay() {
        final LocalDate sunday = LocalDate.parse("2026-12-06");
        assertEquals(sunday, TemporalSort.DAILY.firstDay(sunday));
        assertEquals(LocalDate.parse("2026-11-30"), TemporalSort.WEEKLY.firstDay(sunday));
        assertEquals(LocalDate.parse("2026-12-01"), TemporalSort.MONTHLY.firstDay(sunday));
        assertNull(TemporalSort.SEASONAL.firstDay(sunday));
    }

    @Test
    void aWeekStartsOnTheMondayItIs() {
        final LocalDate monday = LocalDate.parse("2026-11-30");
        assertEquals(monday, TemporalSort.WEEKLY.firstDay(monday));
        assertEquals(LocalDate.parse("2026-11-01"), TemporalSort.MONTHLY.firstDay(monday));
    }
}
