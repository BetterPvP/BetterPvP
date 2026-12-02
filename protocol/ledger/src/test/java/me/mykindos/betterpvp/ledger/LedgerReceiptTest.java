package me.mykindos.betterpvp.ledger;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Map;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Only a posted receipt means coins moved, and a receipt answers only for the accounts it touched. */
class LedgerReceiptTest {

    @Test
    void onlyPostedMeansTheCoinsMoved() {
        for (LedgerStatus status : LedgerStatus.values()) {
            assertEquals(status == LedgerStatus.POSTED, LedgerReceipt.of(status).isPosted(), status.name());
        }
        assertEquals(1, Arrays.stream(LedgerStatus.values()).filter(LedgerStatus::isPosted).count());
    }

    @Test
    void aReceiptAnswersForTheAccountsItTouched() {
        final LedgerReceipt receipt = new LedgerReceipt(LedgerStatus.POSTED, Map.of("player:a", 0L, "clan:1", 75L), 3);

        assertEquals(OptionalLong.of(0), receipt.balance("player:a"));
        assertEquals(OptionalLong.of(75), receipt.balance("clan:1"));
        assertEquals(OptionalLong.empty(), receipt.balance("player:b"));
    }

    @Test
    void aBareReceiptHasNoBalancesAndNoSequence() {
        final LedgerReceipt receipt = LedgerReceipt.of(LedgerStatus.UNAVAILABLE);

        assertTrue(receipt.getBalances().isEmpty());
        assertEquals(0, receipt.getSequence());
        assertFalse(receipt.isPosted());
    }

}
