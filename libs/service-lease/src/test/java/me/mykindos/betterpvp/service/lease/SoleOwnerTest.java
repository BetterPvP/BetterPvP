package me.mykindos.betterpvp.service.lease;

import io.nats.client.Dispatcher;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Only the holder of a recent lease answers, a deposed owner stops for good, and closing hands the lease back. */
class SoleOwnerTest {

    private static final Duration TTL = Duration.ofSeconds(6);

    private final MemoryLease lease = new MemoryLease();
    private final AtomicLong now = new AtomicLong();
    private final AtomicInteger served = new AtomicInteger();
    private final AtomicInteger deposed = new AtomicInteger();
    private final ScheduledExecutorService timer = mock(ScheduledExecutorService.class);
    private final SoleOwner owner = new SoleOwner(lease, timer, served::incrementAndGet, deposed::incrementAndGet, now::get);

    @Test
    void itTakesAFreeLeaseAtOnceAndStartsServing() {
        owner.start();

        assertTrue(owner.isServing());
        assertTrue(owner.answering());
        assertEquals(1, served.get());
    }

    @Test
    void itRenewsEveryQuarterOfTheTtlUntilClosed() {
        final ScheduledFuture<?> ticking = mock(ScheduledFuture.class);
        doReturn(ticking).when(timer).scheduleAtFixedRate(any(), anyLong(), anyLong(), any());

        owner.start();
        verify(timer).scheduleAtFixedRate(any(), eq(1_500L), eq(1_500L), eq(TimeUnit.MILLISECONDS));

        owner.close();
        verify(ticking).cancel(false);
    }

    @Test
    void onTheSystemClockAFreshRenewalAnswers() {
        final SoleOwner systemClock = new SoleOwner(new MemoryLease(), timer, () -> { }, () -> { });

        systemClock.start();

        assertTrue(systemClock.answering());
    }

    @Test
    void aLeaseHeldElsewhereIsWaitedForAndTakenOnceFree() {
        lease.holder = "other";
        owner.start();
        assertFalse(owner.isServing());
        assertFalse(owner.answering());

        lease.holder = null;
        owner.keep();

        assertTrue(owner.answering());
        assertEquals(1, served.get());
    }

    @Test
    void itStopsAnsweringOnceItsLastRenewalIsTwoThirdsOfATtlOld() {
        owner.start();

        now.addAndGet(TTL.toNanos() * 2 / 3);
        assertTrue(owner.answering());

        now.addAndGet(1);
        assertFalse(owner.answering());
        assertTrue(owner.isServing(), "it still holds the lease, it just can't be sure nobody else does");

        owner.keep();
        assertTrue(owner.answering(), "a renewal makes it sure again");
    }

    @Test
    void findingAnotherHolderDeposesItForGood() {
        owner.start();
        lease.holder = "other";

        owner.keep();
        assertFalse(owner.isServing());
        assertEquals(1, deposed.get());

        lease.holder = null;
        owner.keep();
        assertFalse(owner.isServing(), "the other instance may have decided things this one never heard of");
        assertEquals(1, served.get());
        assertEquals(1, deposed.get());
    }

    @Test
    void aDeposedOwnerCanBeClosedFromAnotherThreadWhileItReactsToBeingDeposed() throws Exception {
        // Both services exit when deposed, and the exit waits for a shutdown hook that closes the owner
        final AtomicReference<SoleOwner> self = new AtomicReference<>();
        final AtomicReference<Thread> hook = new AtomicReference<>();
        final SoleOwner exiting = new SoleOwner(lease, timer, () -> { }, () -> {
            final Thread closing = new Thread(() -> self.get().close());
            hook.set(closing);
            closing.start();
            try {
                closing.join(2_000);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }, now::get);
        self.set(exiting);
        exiting.start();
        lease.holder = "other";

        exiting.keep();

        assertFalse(hook.get().isAlive(), "the close waited on the lock the deposing thread still held");
    }

    @Test
    void itSubscribesWhatItAnswersOnOnlyOnceItServes() {
        final Dispatcher dispatcher = mock(Dispatcher.class);
        lease.holder = "other";
        owner.answerOn(dispatcher, "sessions", List.of("bpvp.a", "bpvp.b"));
        owner.start();
        verify(dispatcher, never()).subscribe(anyString(), anyString());

        lease.holder = null;
        owner.keep();

        verify(dispatcher).subscribe("bpvp.a", "sessions");
        verify(dispatcher).subscribe("bpvp.b", "sessions");
    }

    @Test
    void aDeposedOwnerUnsubscribesBeforeItSaysSo() {
        final Dispatcher dispatcher = mock(Dispatcher.class);
        final List<String> order = new ArrayList<>();
        doAnswer(call -> {
            order.add("unsubscribe " + call.getArgument(0));
            return dispatcher;
        }).when(dispatcher).unsubscribe(anyString());
        final SoleOwner watched = new SoleOwner(lease, timer, () -> { }, () -> order.add("deposed"), now::get);
        watched.answerOn(dispatcher, "sessions", List.of("bpvp.a"));
        watched.start();
        lease.holder = "other";

        watched.keep();

        assertEquals(List.of("unsubscribe bpvp.a", "deposed"), order);
    }

    @Test
    void aRequestOnAFreshLeaseIsAdmitted() {
        owner.start();

        assertTrue(owner.admit());
        verify(timer, never()).execute(any());
    }

    @Test
    void aRequestOnAStaleLeaseIsDroppedAndTheLeaseRenewedOnTheTimer() {
        owner.start();
        now.addAndGet(TTL.toNanos());

        assertFalse(owner.admit());

        final ArgumentCaptor<Runnable> renewal = ArgumentCaptor.forClass(Runnable.class);
        verify(timer).execute(renewal.capture());
        renewal.getValue().run();
        assertTrue(owner.admit(), "the renewal made the lease fresh again");
    }

    @Test
    void aRequestToAnOwnerThatDoesNotServeStartsNoRenewal() {
        // Taking the lease is the timer's job, so a stray request does not add attempts
        lease.holder = "other";
        owner.start();

        assertFalse(owner.admit());
        verify(timer, never()).execute(any());
    }

    @Test
    void anUnreachableLeaseKeepsWhatItKnew() {
        owner.start();
        lease.unreachable = true;

        owner.keep();

        assertTrue(owner.isServing());
        assertEquals(0, deposed.get());
    }

    @Test
    void closingHandsTheLeaseBackOnce() {
        owner.start();

        owner.close();
        owner.close();

        assertFalse(owner.isServing());
        assertEquals(1, lease.releases);
        owner.keep();
        assertFalse(owner.isServing(), "a closed owner takes nothing");
    }

    @Test
    void closingWithoutTheLeaseHandsNothingBack() {
        lease.holder = "other";
        owner.start();

        owner.close();

        assertEquals(0, lease.releases);
    }

    @Test
    void aFailedHandBackIsOnlyLogged() {
        owner.start();
        lease.unreachable = true;

        owner.close();

        assertFalse(owner.isServing());
    }

    /** A lease kept in memory: free when nobody holds it, otherwise held by {@link #holder}. */
    private static final class MemoryLease extends OwnerLease {

        String holder;
        boolean unreachable;
        int releases;

        MemoryLease() {
            super(null, "this", TTL);
        }

        @Override
        public boolean acquire() throws IOException {
            check();
            if (holder != null && !holder.equals(instance())) {
                return false;
            }
            holder = instance();
            return true;
        }

        @Override
        public boolean renew() throws IOException {
            check();
            return instance().equals(holder);
        }

        @Override
        public void release() throws IOException {
            check();
            releases++;
            holder = null;
        }

        private void check() throws IOException {
            if (unreachable) {
                throw new IOException("NATS is down");
            }
        }
    }

}
