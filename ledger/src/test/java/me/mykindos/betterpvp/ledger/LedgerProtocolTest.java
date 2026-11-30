package me.mykindos.betterpvp.ledger;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LedgerProtocolTest {

    @Test
    void postingSurvivesTheWire() {
        final String buyer = LedgerAccounts.player(UUID.randomUUID());
        final LedgerPosting posting = new LedgerPosting(List.of(
                new LedgerEntry(buyer, LedgerAccounts.AUCTION_HOUSE, 500, "auction.buy"),
                new LedgerEntry(LedgerAccounts.SHOP, buyer, 20, "shop.sell")), "auction:7");

        assertEquals(posting, LedgerProtocol.decodePosting(LedgerProtocol.encode(posting)));
    }

    @Test
    void aCountLargerThanThePayloadIsInvalidRatherThanAnAllocation() {
        final Map<String, String> payload = Map.of("count", Integer.toString(Integer.MAX_VALUE),
                "0.from", "shop", "0.to", "player:a", "0.amount", "1", "0.reason", "shop.sell");

        assertThrows(IllegalArgumentException.class, () -> LedgerProtocol.decodePosting(payload));
    }

    @Test
    void aNegativeOrUnreadableCountIsInvalid() {
        assertThrows(IllegalArgumentException.class, () -> LedgerProtocol.decodePosting(Map.of("count", "-1")));
        assertThrows(IllegalArgumentException.class, () -> LedgerProtocol.decodePosting(Map.of("count", "lots")));
    }

    @Test
    void receiptSurvivesTheWire() {
        final LedgerReceipt receipt = new LedgerReceipt(LedgerStatus.POSTED, Map.of("player:a", 40L), 12);

        assertEquals(receipt, LedgerProtocol.decodeReceipt(LedgerProtocol.encode(receipt)));
    }
}
