package me.mykindos.betterpvp.core.utilities;

import me.mykindos.betterpvp.core.utilities.UtilTime.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Durations as players see and type them: the best unit for a length, written-out durations, and the "7 d" style
 * lengths punishments and commands take.
 */
class UtilTimeFormatsTest {

    @Test
    @DisplayName("The best unit is the largest one the length reaches, from seconds up to years")
    void theBestUnitIsTheLargestReached() {
        assertEquals("30.0 Seconds", UtilTime.getTime(30_000, 1));
        assertEquals("2.5 Minutes", UtilTime.getTime(150_000, 1));
        assertEquals("3.0 Hours", UtilTime.getTime(3 * 3_600_000, 1));
        assertEquals("2.0 Days", UtilTime.getTime(2 * 86_400_000L, 1));
        assertEquals("1.0 Years", UtilTime.getTime(31_536_000_000L, 1));
    }

    @Test
    @DisplayName("A length can be shown in a chosen unit, or the best one")
    void aChosenUnit() {
        assertEquals("90.0 Minutes", UtilTime.getTime2(5_400_000, TimeUnit.MINUTES, 1));
        assertEquals("1.5 Hours", UtilTime.getTime2(5_400_000, TimeUnit.BEST, 1));
        assertEquals(5_400_000, UtilTime.convert(5_400_000, null, 0));
        assertEquals(1.5, UtilTime.convert(5_400_000, TimeUnit.HOURS, 2));
        assertEquals(0.06, UtilTime.convert(5_400_000, TimeUnit.DAYS, 2));
        assertEquals(0.0, UtilTime.convert(5_400_000, TimeUnit.YEARS, 2));
        assertEquals(5_400.0, UtilTime.convert(5_400_000, TimeUnit.SECONDS, 0));
    }

    @Test
    @DisplayName("Unit names come from the unit or its letter, and the best unit has no name")
    void unitNames() {
        assertEquals("Days", UtilTime.getTimeUnit("d"));
        assertEquals("Seconds", UtilTime.getTimeUnit(TimeUnit.SECONDS));
        assertEquals("Years", UtilTime.getTimeUnit(TimeUnit.YEARS));
        assertEquals("", UtilTime.getTimeUnit(TimeUnit.BEST));
        assertEquals("Hours", UtilTime.getTimeUnit2(3_600_000));
        assertSame(TimeUnit.MINUTES, TimeUnit.getByShortVersion("M"));
        assertNull(TimeUnit.getByShortVersion("w"));
        assertEquals("h", TimeUnit.HOURS.getShortVersion());
    }

    @Test
    @DisplayName("A written-out duration names each part, ends with a space, and a sub-second one says so")
    void writtenOutDurations() {
        assertEquals("1 day 2 hours 1 minute 5 seconds ",
                UtilTime.humanReadableFormat(Duration.ofDays(1).plusHours(2).plusMinutes(1).plusSeconds(5)));
        assertEquals("2 days 1 hour 3 minutes 1 second ",
                UtilTime.humanReadableFormat(Duration.ofDays(2).plusHours(1).plusMinutes(3).plusSeconds(1)));
        assertEquals("0 seconds", UtilTime.humanReadableFormat(Duration.ZERO));
        assertEquals("under 1 second", UtilTime.humanReadableFormat(Duration.ofMillis(400)));
    }

    @Test
    @DisplayName("A typed length is a number and a unit letter or name, and perm is -1")
    void typedLengths() {
        assertEquals(-1, UtilTime.parseTimeString("PERM"));
        assertEquals(7L * 86_400_000, UtilTime.parseTimeString("7 d"));
        assertEquals(30_000, UtilTime.parseTimeString("30", "s"));
        assertEquals(2 * 3_600_000, UtilTime.parseTimeString(new String[]{"2", "hours"}));
        assertEquals(5 * 60_000, UtilTime.parseTimeString("5", "minutes"));
        assertEquals(365L * 86_400_000, UtilTime.parseTimeString("1", "y"));
        assertEquals(12, UtilTime.parseTimeString("12", "b"));
        assertThrows(NumberFormatException.class, () -> UtilTime.parseTimeString("x d"));
        assertThrows(IllegalArgumentException.class, () -> UtilTime.parseTimeString("3", "weeks"));
    }

    @Test
    @DisplayName("A moment is written as a date and time, and elapsed is strictly after the wait")
    void datesAndElapsed() {
        final LocalDateTime moment = LocalDateTime.of(2026, 12, 1, 9, 5, 0);

        assertTrue(UtilTime.getDateTime(moment).contains("2026"));
        assertFalse(UtilTime.getDateTime(System.currentTimeMillis()).isBlank());
        assertTrue(UtilTime.elapsed(System.currentTimeMillis() - 1_000, 500));
        assertFalse(UtilTime.elapsed(System.currentTimeMillis(), 500));
    }
}
