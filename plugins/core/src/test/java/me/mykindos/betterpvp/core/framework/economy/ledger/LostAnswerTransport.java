package me.mykindos.betterpvp.core.framework.economy.ledger;

import me.mykindos.betterpvp.ledger.LedgerEntry;
import me.mykindos.betterpvp.ledger.LedgerPosting;
import me.mykindos.betterpvp.ledger.LedgerProtocol;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.ledger.LedgerTransport;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A ledger service whose answers can be lost: every posting lands as the real service would land it, at most once
 * per reference, but the next {@link #loseAnswers} answers come back UNAVAILABLE.
 */
public final class LostAnswerTransport implements LedgerTransport {

    private final Map<String, String> landed = new HashMap<>();
    private final Map<String, Long> balances = new HashMap<>();
    private final AtomicInteger postings = new AtomicInteger();
    private long sequence;
    /** How many of the next answers are lost after their posting has landed. */
    public int loseAnswers;

    /** A ledger over this service that answers and retries on the calling thread, so a test sees every answer at once. */
    public ServiceLedger ledger() {
        return new ServiceLedger(this, Runnable::run, Runnable::run);
    }

    /** A ledger over this service that answers on the calling thread and runs each retry on {@code retryDelay}. */
    public ServiceLedger ledger(@NotNull Executor retryDelay) {
        return new ServiceLedger(this, Runnable::run, retryDelay);
    }

    /** How many postings moved coins. */
    public int postings() {
        return postings.get();
    }

    public long balance(@NotNull String account) {
        return balances.getOrDefault(account, 0L);
    }

    @Override
    public synchronized @NotNull CompletableFuture<LedgerReceipt> ask(@NotNull String topic,
                                                                     @NotNull Map<String, String> payload) {
        if (LedgerProtocol.OPEN.equals(topic)) {
            // An account the service has not seen takes the balance it is opened with, as the real service does
            final String account = LedgerProtocol.openAccount(payload);
            balances.putIfAbsent(account, LedgerProtocol.openingBalance(payload));
            return CompletableFuture.completedFuture(
                    new LedgerReceipt(LedgerStatus.POSTED, Map.of(account, balances.get(account)), ++sequence));
        }
        final LedgerReceipt receipt = land(LedgerProtocol.decodePosting(payload));
        if (loseAnswers > 0) {
            loseAnswers--;
            return CompletableFuture.completedFuture(LedgerReceipt.of(LedgerStatus.UNAVAILABLE));
        }
        return CompletableFuture.completedFuture(receipt);
    }

    private LedgerReceipt land(LedgerPosting posting) {
        final String reference = posting.getReference();
        if (reference != null && landed.containsKey(reference)) {
            return landed.get(reference).equals(posting.fingerprint())
                    ? new LedgerReceipt(LedgerStatus.POSTED, Map.copyOf(balances), sequence)
                    : LedgerReceipt.of(LedgerStatus.DUPLICATE);
        }
        if (reference != null) {
            landed.put(reference, posting.fingerprint());
        }
        for (LedgerEntry entry : posting.getEntries()) {
            balances.merge(entry.getFrom(), -entry.getAmount(), Long::sum);
            balances.merge(entry.getTo(), entry.getAmount(), Long::sum);
        }
        postings.incrementAndGet();
        return new LedgerReceipt(LedgerStatus.POSTED, Map.copyOf(balances), ++sequence);
    }

    @Override
    public boolean isAvailable() {
        return true;
    }
}
