package me.mykindos.betterpvp.ledger.service;

import me.mykindos.betterpvp.ledger.LedgerEntry;
import me.mykindos.betterpvp.ledger.LedgerPosting;
import me.mykindos.betterpvp.ledger.LedgerProtocol;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A request the ledger cannot read is invalid, and a ledger that cannot reach its database is unavailable. */
class LedgerRequestsTest {

    private final LedgerStore store = mock(LedgerStore.class);
    private final LedgerRequests requests = new LedgerRequests(store);

    @Test
    void aPostingIsHandedToTheStore() {
        final LedgerPosting posting = LedgerPosting.of(new LedgerEntry("system:shop", "player:a", 5, "shop.sell"));
        when(store.post(posting)).thenReturn(new LedgerReceipt(LedgerStatus.POSTED, Map.of("player:a", 5L), 1));

        assertEquals(LedgerStatus.POSTED, status(LedgerProtocol.POST, LedgerProtocol.encode(posting)));
    }

    @Test
    void anOpenRequestIsHandedToTheStore() {
        when(store.open("player:a", 50)).thenReturn(new LedgerReceipt(LedgerStatus.POSTED, Map.of("player:a", 50L), 2));

        assertEquals(LedgerStatus.POSTED, status(LedgerProtocol.OPEN, LedgerProtocol.encodeOpen("player:a", 50)));
    }

    @Test
    void anUnknownTopicIsInvalid() {
        assertEquals(LedgerStatus.INVALID, status("ledger.withdraw-everything", Map.of()));
    }

    @Test
    void anUnreadablePostingIsInvalidAndNeverReachesTheStore() {
        assertEquals(LedgerStatus.INVALID, status(LedgerProtocol.POST, Map.of("count", "1")));
        verify(store, never()).post(any());
    }

    @Test
    void aStoreThatCannotReachItsDatabaseIsUnavailable() {
        when(store.open("player:a", 50)).thenThrow(new IllegalStateException("database down"));

        assertEquals(LedgerStatus.UNAVAILABLE, status(LedgerProtocol.OPEN, LedgerProtocol.encodeOpen("player:a", 50)));
    }

    private LedgerStatus status(String topic, Map<String, String> payload) {
        return LedgerProtocol.decodeReceipt(requests.answer(topic, payload)).getStatus();
    }

}
