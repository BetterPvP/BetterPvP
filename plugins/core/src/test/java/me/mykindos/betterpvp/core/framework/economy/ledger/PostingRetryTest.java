package me.mykindos.betterpvp.core.framework.economy.ledger;

import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A lost answer is asked about again, waiting longer each time up to half a minute, until the ledger answers. */
class PostingRetryTest {

    @Test
    void eachRetryWaitsTwiceAsLongUpToHalfAMinute() {
        final Deque<LedgerStatus> answers = new ArrayDeque<>(List.of(LedgerStatus.UNAVAILABLE,
                LedgerStatus.UNAVAILABLE, LedgerStatus.UNAVAILABLE, LedgerStatus.UNAVAILABLE, LedgerStatus.UNAVAILABLE,
                LedgerStatus.UNAVAILABLE, LedgerStatus.UNAVAILABLE, LedgerStatus.POSTED));
        final List<Duration> waits = new ArrayList<>();
        final AtomicInteger told = new AtomicInteger();

        final LedgerReceipt receipt = PostingRetry.untilAnswered(
                () -> CompletableFuture.completedFuture(LedgerReceipt.of(answers.poll())), told::incrementAndGet,
                wait -> {
                    waits.add(wait);
                    return Runnable::run;
                }).join();

        assertEquals(LedgerStatus.POSTED, receipt.getStatus());
        assertEquals(List.of(1L, 2L, 4L, 8L, 16L, 30L, 30L), waits.stream().map(Duration::toSeconds).toList());
        assertEquals(1, told.get(), "the caller hears once that the posting is still waiting");
    }

    @Test
    void anAnswerIsNotAskedAgain() {
        final AtomicInteger asked = new AtomicInteger();

        final LedgerReceipt receipt = PostingRetry.untilAnswered(() -> {
            asked.incrementAndGet();
            return CompletableFuture.completedFuture(LedgerReceipt.of(LedgerStatus.INSUFFICIENT_FUNDS));
        }, null, wait -> Runnable::run).join();

        assertEquals(LedgerStatus.INSUFFICIENT_FUNDS, receipt.getStatus());
        assertEquals(1, asked.get());
    }
}
