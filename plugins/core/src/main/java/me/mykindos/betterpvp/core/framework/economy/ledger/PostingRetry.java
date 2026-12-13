package me.mykindos.betterpvp.core.framework.economy.ledger;

import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Sends a referenced posting again for as long as its answer is lost, so it ends with an answer the ledger gave. The
 * reference makes every attempt the same posting, which lands at most once. This is the only place a posting is
 * retried, so callers see only whether it posted or was refused.
 */
final class PostingRetry {

    private PostingRetry() {
    }

    /** Runs each retry after the wait it is given. */
    static @NotNull Function<Duration, Executor> realDelays() {
        return wait -> CompletableFuture.delayedExecutor(wait.toMillis(), TimeUnit.MILLISECONDS);
    }

    /**
     * Completes with the first answer that is not {@link LedgerStatus#UNAVAILABLE}, waiting a second before the first
     * retry and twice as long before each one after, up to half a minute.
     *
     * @param stillWaiting runs once, when the first answer is lost
     */
    static @NotNull CompletableFuture<LedgerReceipt> untilAnswered(
            @NotNull Supplier<CompletableFuture<LedgerReceipt>> posting, @Nullable Runnable stillWaiting,
            @NotNull Function<Duration, Executor> delays) {
        return attempt(posting, stillWaiting, delays, Duration.ofSeconds(1));
    }

    private static @NotNull CompletableFuture<LedgerReceipt> attempt(
            @NotNull Supplier<CompletableFuture<LedgerReceipt>> posting, @Nullable Runnable stillWaiting,
            @NotNull Function<Duration, Executor> delays, @NotNull Duration wait) {
        return posting.get().thenCompose(receipt -> {
            if (receipt.getStatus() != LedgerStatus.UNAVAILABLE) {
                return CompletableFuture.completedFuture(receipt);
            }
            if (stillWaiting != null) {
                stillWaiting.run();
            }
            final Duration doubled = wait.multipliedBy(2);
            final Duration next = doubled.toSeconds() > 30 ? Duration.ofSeconds(30) : doubled;
            return CompletableFuture.supplyAsync(() -> null, delays.apply(wait))
                    .thenCompose(ignored -> attempt(posting, null, delays, next));
        });
    }
}
