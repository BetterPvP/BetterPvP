package me.mykindos.betterpvp.clans.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class EventIdsTest {

    @Test
    void idsKeepRisingWhenMoreThanASequenceFallInOneMillisecond() {
        final EventIds ids = new EventIds();
        long previous = ids.next();
        for (int i = 0; i < 2_000; i++) {
            final long next = ids.next();
            assertTrue(next > previous, "id " + i + " did not rise");
            previous = next;
        }
    }
}
