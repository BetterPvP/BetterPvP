package me.mykindos.betterpvp.sessions;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SessionProtocolTest {

    @Test
    void leasesReadBackAsWritten() {
        final Map<UUID, Long> leases = Map.of(UUID.randomUUID(), 1L, UUID.randomUUID(), Long.MAX_VALUE);
        assertEquals(leases, SessionProtocol.decodeLeases(SessionProtocol.encodeLeases(leases)));
        assertEquals(Map.of(), SessionProtocol.decodeLeases(""));
    }

    @Test
    void anUnreadableLeaseIsSkippedAndTheRestKept() {
        final UUID player = UUID.randomUUID();
        assertEquals(Map.of(player, 7L), SessionProtocol.decodeLeases("nonsense," + player + ":7,x:y"));
    }

    @Test
    void anEntryWithoutAPlayerOrWithAnExtraFieldIsSkipped() {
        final UUID player = UUID.randomUUID();
        assertEquals(Map.of(player, 3L),
                SessionProtocol.decodeLeases(":5," + player + ":3," + UUID.randomUUID() + ":4:9," + UUID.randomUUID() + ":"));
    }

    @Test
    void aLaterEntryForTheSamePlayerWins() {
        final UUID player = UUID.randomUUID();
        assertEquals(Map.of(player, 9L), SessionProtocol.decodeLeases(player + ":2," + player + ":9"));
    }
}
