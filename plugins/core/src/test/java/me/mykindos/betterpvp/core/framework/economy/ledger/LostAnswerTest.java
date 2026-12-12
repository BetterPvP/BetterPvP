package me.mykindos.betterpvp.core.framework.economy.ledger;

import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A lost answer from the ledger service, after the coins moved, must not leave the sender guessing. */
class LostAnswerTest {

    private final LostAnswerTransport service = new LostAnswerTransport();
    private final ServiceLedger ledger = service.ledger();

    @Test
    void aMoveWhoseAnswerIsLostIsAskedAgainAndLandsOnce() {
        final AtomicLong cached = new AtomicLong();
        final LedgerParty player = LedgerParty.held(LedgerAccounts.player(UUID.randomUUID()), new AtomicBalance(cached));
        ledger.open(player).join();
        service.loseAnswers = 1;

        final var receipt = ledger.move(LedgerParty.system(LedgerAccounts.WORLD), player, 5, "coin.pickup").join();

        assertEquals(LedgerStatus.POSTED, receipt.getStatus());
        assertEquals(1, service.postings());
        assertEquals(5, cached.get());
    }

    /** A cached balance kept in a field. */
    @RequiredArgsConstructor
    private static final class AtomicBalance implements LedgerBalance {

        private final AtomicLong value;

        @Override
        public long get() {
            return value.get();
        }

        @Override
        public void set(long balance) {
            value.set(balance);
        }
    }
}
