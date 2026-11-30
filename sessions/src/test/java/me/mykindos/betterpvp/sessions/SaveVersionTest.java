package me.mykindos.betterpvp.sessions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every save made under a newer lease outranks every save made under an older one. */
class SaveVersionTest {

    private static final long SAVES_PER_LEASE = 1L << SessionProtocol.SAVES_PER_EPOCH_BITS;

    @Test
    void theFirstLeaseStartsAtZero() {
        assertEquals(0, SessionProtocol.firstVersion(0));
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 1, 2, 1_000, 1L << 30})
    void theLastSaveOfALeaseIsBelowTheFirstSaveOfTheNext(long epoch) {
        final long lastOfThisLease = SessionProtocol.firstVersion(epoch) + SAVES_PER_LEASE - 1;

        assertTrue(lastOfThisLease < SessionProtocol.firstVersion(epoch + 1));
    }

    @Test
    void eachLeaseHasRoomForAMillionSaves() {
        assertEquals(SAVES_PER_LEASE, SessionProtocol.firstVersion(1) - SessionProtocol.firstVersion(0));
        assertTrue(SAVES_PER_LEASE >= 1_000_000);
    }

    @Test
    void versionsGrowWithTheEpoch() {
        long previous = -1;
        for (long epoch = 0; epoch < 100; epoch++) {
            final long first = SessionProtocol.firstVersion(epoch);
            assertTrue(first > previous);
            previous = first;
        }
    }

}
