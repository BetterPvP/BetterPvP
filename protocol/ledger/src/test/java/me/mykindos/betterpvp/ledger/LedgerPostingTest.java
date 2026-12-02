package me.mykindos.betterpvp.ledger;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** What makes a posting malformed, and what tells a retry from a different posting. */
class LedgerPostingTest {

    private final String alice = LedgerAccounts.player(UUID.randomUUID());
    private final String bob = LedgerAccounts.player(UUID.randomUUID());

    @Test
    void aWellFormedPostingHasNoProblem() {
        assertNull(new LedgerPosting(List.of(entry(alice, bob, 10), entry(bob, LedgerAccounts.SHOP, 1)), "ref").problem());
    }

    @Test
    void aPostingWithoutEntriesNeverLands() {
        assertEquals("no entries", new LedgerPosting(List.of(), null).problem());
    }

    @Test
    void zeroAndNegativeAmountsNeverLand() {
        assertEquals("amount must be positive", LedgerPosting.of(entry(alice, bob, 0)).problem());
        assertEquals("amount must be positive", LedgerPosting.of(entry(alice, bob, -5)).problem());
    }

    @Test
    void oneBadEntrySpoilsTheWholePosting() {
        assertEquals("amount must be positive",
                new LedgerPosting(List.of(entry(alice, bob, 10), entry(bob, alice, 0)), null).problem());
    }

    @Test
    void movingCoinsToTheSameAccountNeverLands() {
        assertEquals("from and to are the same account", LedgerPosting.of(entry(alice, alice, 10)).problem());
    }

    @Test
    void aRetryWithTheSameEntriesHasTheSameFingerprint() {
        final LedgerPosting first = new LedgerPosting(List.of(entry(alice, bob, 10)), "ref");
        final LedgerPosting retry = new LedgerPosting(List.of(entry(alice, bob, 10)), "ref");

        assertEquals(first.fingerprint(), retry.fingerprint());
    }

    @Test
    void theReasonIsNotPartOfTheFingerprint() {
        final LedgerPosting first = LedgerPosting.of(new LedgerEntry(alice, bob, 10, "shop.buy"));
        final LedgerPosting relabelled = LedgerPosting.of(new LedgerEntry(alice, bob, 10, "auction.buy"));

        assertEquals(first.fingerprint(), relabelled.fingerprint());
    }

    @Test
    void anotherAmountDirectionOrOrderIsADifferentPosting() {
        final String original = new LedgerPosting(List.of(entry(alice, bob, 10), entry(bob, LedgerAccounts.SHOP, 1)), null)
                .fingerprint();

        assertNotEquals(original, new LedgerPosting(List.of(entry(alice, bob, 11), entry(bob, LedgerAccounts.SHOP, 1)), null).fingerprint());
        assertNotEquals(original, new LedgerPosting(List.of(entry(bob, alice, 10), entry(bob, LedgerAccounts.SHOP, 1)), null).fingerprint());
        assertNotEquals(original, new LedgerPosting(List.of(entry(bob, LedgerAccounts.SHOP, 1), entry(alice, bob, 10)), null).fingerprint());
    }

    private static LedgerEntry entry(String from, String to, long amount) {
        return new LedgerEntry(from, to, amount, "test");
    }

}
