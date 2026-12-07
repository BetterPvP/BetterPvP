package me.mykindos.betterpvp.ledger;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Postings, open requests and receipts survive the wire, and a payload that is not one of them is refused. */
class LedgerProtocolTest {

    private static final LedgerPosting SALE = LedgerPosting.of(new LedgerEntry(LedgerAccounts.SHOP, "player:a", 5, "shop.sell"));

    @Test
    void postingSurvivesTheWire() {
        final String buyer = LedgerAccounts.player(UUID.randomUUID());
        final LedgerPosting posting = new LedgerPosting(List.of(
                new LedgerEntry(buyer, LedgerAccounts.AUCTION_HOUSE, 500, "auction.buy"),
                new LedgerEntry(LedgerAccounts.SHOP, buyer, 20, "shop.sell")), "auction:7");

        assertEquals(posting, LedgerProtocol.decodePosting(LedgerProtocol.encode(posting)));
    }

    @Test
    void theItemAnEntryPaidForSurvivesTheWire() {
        final LedgerPosting trade = new LedgerPosting(List.of(
                new LedgerEntry("player:a", LedgerAccounts.SHOP, 30, "shop.buy", "minecraft:cobblestone", 3),
                new LedgerEntry(LedgerAccounts.SHOP, "player:a", 5, "shop.sell")), "move:1");

        final LedgerPosting decoded = LedgerProtocol.decodePosting(LedgerProtocol.encode(trade));

        assertEquals(trade, decoded);
        assertNull(decoded.getEntries().get(1).getItem());
        assertEquals(0, decoded.getEntries().get(1).getQuantity());
    }

    @Test
    void anItemDoesNotChangeWhatCountsAsTheSamePosting() {
        final LedgerEntry bare = new LedgerEntry("player:a", LedgerAccounts.SHOP, 30, "shop.buy");
        final LedgerEntry described = new LedgerEntry("player:a", LedgerAccounts.SHOP, 30, "shop.buy", "minecraft:dirt", 3);

        assertEquals(LedgerPosting.of(bare).fingerprint(), LedgerPosting.of(described).fingerprint());
    }

    @Test
    void anItemWithoutItsQuantityIsRefused() {
        final Map<String, String> wire = new HashMap<>(LedgerProtocol.encode(SALE));
        wire.put("0.item", "minecraft:dirt");

        assertThrows(IllegalArgumentException.class, () -> LedgerProtocol.decodePosting(wire));
    }

    @Test
    void aBalanceAnnouncementSurvivesTheWire() {
        final Map<String, String> payload = LedgerProtocol.encodeBalance("player:a", 250, 9);

        assertEquals("player:a", LedgerProtocol.balanceAccount(payload));
        assertEquals(250, LedgerProtocol.balanceAmount(payload));
        assertEquals(9, LedgerProtocol.balanceSequence(payload));
    }

    @Test
    void aBalanceAnnouncementMissingAFieldIsInvalid() {
        assertThrows(IllegalArgumentException.class, () -> LedgerProtocol.balanceAmount(Map.of("account", "player:a")));
        assertThrows(IllegalArgumentException.class, () -> LedgerProtocol.balanceSequence(Map.of("balance", "lots")));
    }

    @Test
    void receiptSurvivesTheWire() {
        final LedgerReceipt receipt = new LedgerReceipt(LedgerStatus.POSTED, Map.of("player:a", 40L), 12);

        assertEquals(receipt, LedgerProtocol.decodeReceipt(LedgerProtocol.encode(receipt)));
    }

    @Test
    void aPostingWithoutReferenceStaysWithout() {
        final Map<String, String> wire = LedgerProtocol.encode(SALE);

        assertFalse(wire.containsKey("reference"));
        assertNull(LedgerProtocol.decodePosting(wire).getReference());
    }

    @Test
    void aPostingMissingAnEntryFieldIsRefused() {
        final Map<String, String> wire = new HashMap<>(LedgerProtocol.encode(SALE));
        // Renamed rather than removed, so the payload still holds as many fields as its count says
        wire.put("0.destination", wire.remove("0.to"));

        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> LedgerProtocol.decodePosting(wire));
        assertEquals("missing 0.to", error.getMessage());
    }

    @Test
    void aPostingWithoutACountIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> LedgerProtocol.decodePosting(Map.of()));
    }

    @Test
    void anAmountThatIsNotANumberIsRefused() {
        final Map<String, String> wire = new HashMap<>(LedgerProtocol.encode(SALE));
        wire.put("0.amount", "five");

        assertThrows(IllegalArgumentException.class, () -> LedgerProtocol.decodePosting(wire));
    }

    @Test
    void aCountLargerThanTheEntriesSentIsRefused() {
        final Map<String, String> wire = new HashMap<>(LedgerProtocol.encode(SALE));
        wire.put("count", "2");

        assertThrows(IllegalArgumentException.class, () -> LedgerProtocol.decodePosting(wire));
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
    void anOpenRequestSurvivesTheWire() {
        final Map<String, String> wire = LedgerProtocol.encodeOpen("clan:9", 1250);

        assertEquals("clan:9", LedgerProtocol.openAccount(wire));
        assertEquals(1250, LedgerProtocol.openingBalance(wire));
    }

    @Test
    void anOpenRequestMissingAFieldIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> LedgerProtocol.openAccount(Map.of("opening", "1")));
        assertThrows(IllegalArgumentException.class, () -> LedgerProtocol.openingBalance(Map.of("account", "clan:9")));
    }

    @Test
    void aReceiptWithoutASequenceReadsAsZero() {
        final LedgerReceipt receipt = LedgerProtocol.decodeReceipt(Map.of("status", "DUPLICATE"));

        assertEquals(LedgerStatus.DUPLICATE, receipt.getStatus());
        assertEquals(0, receipt.getSequence());
        assertTrue(receipt.getBalances().isEmpty());
    }

    @Test
    void aReceiptWithoutAKnownStatusIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> LedgerProtocol.decodeReceipt(Map.of("status", "MAYBE")));
        assertThrows(IllegalArgumentException.class, () -> LedgerProtocol.decodeReceipt(Map.of()));
    }

    @Test
    void onlyBalanceFieldsReadAsBalances() {
        final LedgerReceipt receipt = LedgerProtocol.decodeReceipt(
                Map.of("status", "POSTED", "sequence", "4", "balance.player:a", "10", "note", "ignored"));

        assertEquals(Map.of("player:a", 10L), receipt.getBalances());
    }

}
