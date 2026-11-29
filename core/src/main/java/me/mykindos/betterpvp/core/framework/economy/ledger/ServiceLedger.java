package me.mykindos.betterpvp.core.framework.economy.ledger;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import me.mykindos.betterpvp.ledger.LedgerPosting;
import me.mykindos.betterpvp.ledger.LedgerProtocol;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.ledger.LedgerTransport;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * The ledger as the ledger service keeps it. Every posting is a request to the service, and each held account's
 * cached balance, such as a player's {@code BALANCE} property, is set to the balance the service answers with.
 * <p>
 * Answers arrive in any order, so each account remembers the sequence of the answer it last took and ignores older
 * ones.
 */
public class ServiceLedger implements Ledger {

    private static final int ATTEMPTS = 4;
    private static final Duration RETRY_DELAY = Duration.ofMillis(500);

    private final LedgerTransport transport;
    private final Executor mainThread;
    private final Executor retryDelay;
    private final Cache<String, Long> sequences = Caffeine.newBuilder().expireAfterAccess(Duration.ofHours(6)).build();

    public ServiceLedger(@NotNull LedgerTransport transport, @NotNull Executor mainThread) {
        this(transport, mainThread, CompletableFuture.delayedExecutor(RETRY_DELAY.toMillis(), TimeUnit.MILLISECONDS));
    }

    /** @param retryDelay runs each retry after a lost answer, once the ledger has had a moment */
    ServiceLedger(@NotNull LedgerTransport transport, @NotNull Executor mainThread, @NotNull Executor retryDelay) {
        this.transport = transport;
        this.mainThread = mainThread;
        this.retryDelay = retryDelay;
    }

    @Override
    public @NotNull CompletableFuture<LedgerReceipt> post(@NotNull List<Movement> movements,
                                                          @Nullable String reference) {
        final LedgerPosting posting = Movement.posting(movements, reference);
        if (posting.problem() != null) {
            return CompletableFuture.completedFuture(LedgerReceipt.of(LedgerStatus.INVALID));
        }
        final Map<String, LedgerBalance> holders = new HashMap<>();
        for (Movement movement : movements) {
            track(movement.getFrom(), holders);
            track(movement.getTo(), holders);
        }

        final Map<String, String> payload = LedgerProtocol.encode(posting);
        final CompletableFuture<LedgerReceipt> answer = reference == null
                ? transport.ask(LedgerProtocol.POST, payload)
                : askUntilAnswered(payload, ATTEMPTS);
        return answer.thenApplyAsync(receipt -> cache(receipt, holders), mainThread);
    }

    /**
     * Asks again while the answer is lost. A referenced posting lands at most once, and asking again answers whether it
     * did, so a retry cannot move coins twice.
     */
    private @NotNull CompletableFuture<LedgerReceipt> askUntilAnswered(@NotNull Map<String, String> payload, int attempts) {
        return transport.ask(LedgerProtocol.POST, payload).thenCompose(receipt -> {
            if (receipt.getStatus() != LedgerStatus.UNAVAILABLE || attempts <= 1) {
                return CompletableFuture.completedFuture(receipt);
            }
            return CompletableFuture.supplyAsync(() -> null, retryDelay)
                    .thenCompose(ignored -> askUntilAnswered(payload, attempts - 1));
        });
    }

    @Override
    public @NotNull CompletableFuture<LedgerReceipt> open(@NotNull LedgerParty party) {
        final LedgerBalance balance = party.getBalance();
        if (balance == null) {
            return CompletableFuture.completedFuture(LedgerReceipt.of(LedgerStatus.INVALID));
        }
        return transport.ask(LedgerProtocol.OPEN, LedgerProtocol.encodeOpen(party.getAccount(), balance.get()))
                .thenApplyAsync(receipt -> cache(receipt, Map.of(party.getAccount(), balance)), mainThread);
    }

    @Override
    public boolean isAvailable() {
        return transport.isAvailable();
    }

    private static void track(@NotNull LedgerParty party, @NotNull Map<String, LedgerBalance> holders) {
        if (party.getBalance() != null) {
            holders.put(party.getAccount(), party.getBalance());
        }
    }

    private @NotNull LedgerReceipt cache(@NotNull LedgerReceipt receipt, @NotNull Map<String, LedgerBalance> holders) {
        if (!receipt.isPosted()) {
            return receipt;
        }
        receipt.getBalances().forEach((account, balance) -> {
            final LedgerBalance holder = holders.get(account);
            final Long seen = sequences.getIfPresent(account);
            if (holder == null || (seen != null && seen > receipt.getSequence())) {
                return;
            }
            sequences.put(account, receipt.getSequence());
            holder.set(balance);
        });
        return receipt;
    }
}
