package me.mykindos.betterpvp.core.world.logger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The separator in the numbers follows the machine's locale, so the checks accept either. */
@DisplayName("A world log's age reads in its largest whole unit")
class WorldLogTimeFormatTest {

    @Test
    @DisplayName("each age is given in the biggest unit it has reached, to two places")
    void largestUnit() {
        assertAge("1[.,]50/m ago", Duration.ofSeconds(90));
        assertAge("2[.,]00/h ago", Duration.ofHours(2));
        assertAge("3[.,]00/d ago", Duration.ofDays(3));
        assertAge("2[.,]00/w ago", Duration.ofDays(14));
        assertAge("1[.,]00/y ago", Duration.ofDays(365));
        assertAge("5[.,]00/s ago", Duration.ofSeconds(5));
    }

    @Test
    @DisplayName("under a second, or in the future, it reads 0/s ago")
    void tooRecent() {
        assertEquals("0/s ago", WorldLogTimeFormat.toDuration(Instant.now()));
        assertEquals("0/s ago", WorldLogTimeFormat.toDuration(Instant.now().plusSeconds(60)));
    }

    private static void assertAge(String pattern, Duration age) {
        final String formatted = WorldLogTimeFormat.toDuration(Instant.now().minus(age));
        assertTrue(formatted.matches(pattern), formatted + " should match " + pattern);
    }
}
