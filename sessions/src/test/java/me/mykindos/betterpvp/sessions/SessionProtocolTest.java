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
}
