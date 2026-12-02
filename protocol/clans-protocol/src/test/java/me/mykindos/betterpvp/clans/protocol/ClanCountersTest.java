package me.mykindos.betterpvp.clans.protocol;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClanCountersTest {

    @Test
    void energyExperienceAndPointsAreCountedAndNothingElse() {
        assertTrue(ClanCounters.isCounter(ClanCounters.ENERGY));
        assertTrue(ClanCounters.isCounter(ClanCounters.EXPERIENCE));
        assertTrue(ClanCounters.isCounter(ClanCounters.POINTS));
        assertFalse(ClanCounters.isCounter("BALANCE"));
    }

    @Test
    void energyIsCappedAndPointsNeverGoBelowZero() {
        assertEquals(BigDecimal.valueOf(100_000), ClanCounters.max(ClanCounters.ENERGY));
        assertNull(ClanCounters.min(ClanCounters.ENERGY));
        assertEquals(BigDecimal.ZERO, ClanCounters.min(ClanCounters.POINTS));
        assertNull(ClanCounters.max(ClanCounters.POINTS));
        assertNull(ClanCounters.min(ClanCounters.EXPERIENCE));
        assertNull(ClanCounters.max("BALANCE"));
        assertNull(ClanCounters.min("BALANCE"));
    }

    @Test
    void aDrainTakesTwentyFivePerChunkOverTwelvePeriods() {
        assertEquals(2, ClanCounters.energyDrain(0));
        assertEquals(2, ClanCounters.energyDrain(1));
        assertEquals(20, ClanCounters.energyDrain(10));
    }

    @Test
    void timesInTheSameFiveMinutesShareADrainPeriod() {
        final long start = 10 * ClanCounters.ENERGY_DRAIN_PERIOD_MILLIS;
        assertEquals(10, ClanCounters.drainPeriod(start));
        assertEquals(10, ClanCounters.drainPeriod(start + ClanCounters.ENERGY_DRAIN_PERIOD_MILLIS - 1));
        assertEquals(11, ClanCounters.drainPeriod(start + ClanCounters.ENERGY_DRAIN_PERIOD_MILLIS));
    }

    @Test
    void aReplyCarriesWhatTheOpProduced() {
        final ClanReply reply = ClanReply.fromPayload(ClanReply.applied(4L, "998").toPayload());

        assertTrue(reply.isApplied());
        assertEquals("998", reply.getValue());
        assertNull(ClanReply.fromPayload(ClanReply.applied(5L).toPayload()).getValue());
    }
}
