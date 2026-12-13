package me.mykindos.betterpvp.sessions.service;

import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LeaseBookTest {

    private final AtomicLong now = new AtomicLong(1_000_000);
    private final LeaseBook book = new LeaseBook(10_000, 5_000, now::get);
    private final UUID player = UUID.randomUUID();

    @Test
    void anOwnedPlayerIsHeldUntilReleased() {
        final Claim first = book.claim(player, "A");
        assertTrue(first.isGranted());

        final Claim second = book.claim(player, "B");
        assertFalse(second.isGranted());
        assertEquals("A", second.getHolder());
        assertFalse(book.claim(player, "A").isGranted());

        assertFalse(book.release(player, "B", first.getEpoch()));
        assertTrue(book.release(player, "A", first.getEpoch()));
        final Claim third = book.claim(player, "B");
        assertTrue(third.isGranted());
        assertTrue(third.getEpoch() > first.getEpoch());
    }

    @Test
    void aSilentOwnerLosesThePlayerWhenTheLeaseRunsOut() {
        final Claim first = book.claim(player, "A");
        now.addAndGet(9_000);
        assertFalse(book.claim(player, "B").isGranted());

        now.addAndGet(1_000);
        final Claim taken = book.claim(player, "B");
        assertTrue(taken.isGranted());
        assertFalse(book.release(player, "A", first.getEpoch()));
    }

    @Test
    void aHeartbeatKeepsTheLease() {
        book.claim(player, "A");
        now.addAndGet(9_000);
        book.heartbeat("A");
        now.addAndGet(9_000);
        assertFalse(book.claim(player, "B").isGranted());
    }

    @Test
    void aLeaseWhoseReleaseWasLostIsDroppedOnceItsHolderStopsListingItForLong() {
        book.claim(player, "A");
        // A lets the player go and its release never arrives, but it keeps heartbeating without them
        for (long waited = 0; waited < LeaseBook.UNLISTED_MILLIS; waited += 5_000) {
            book.heartbeat("A", Map.of());
            assertFalse(book.claim(player, "B").isGranted(), "A may still be saving the player");
            now.addAndGet(5_000);
        }
        book.heartbeat("A", Map.of());

        assertTrue(book.claim(player, "B").isGranted());
    }

    @Test
    void aListedLeaseIsKeptForAsLongAsItIsListed() {
        final Claim held = book.claim(player, "A");
        for (long waited = 0; waited < LeaseBook.UNLISTED_MILLIS * 2; waited += 5_000) {
            now.addAndGet(5_000);
            book.heartbeat("A", Map.of(player, held.getEpoch()));
        }

        assertFalse(book.claim(player, "B").isGranted());
    }

    @Test
    void anotherServersHeartbeatDropsNothingOfA() {
        book.claim(player, "A");
        now.addAndGet(LeaseBook.UNLISTED_MILLIS);
        book.heartbeat("A");
        book.heartbeat("B", Map.of());

        assertEquals("A", book.claim(player, "B").getHolder());
    }

    @Test
    void aHeartbeatWithoutAListKeepsEveryLeaseOfItsServer() {
        book.claim(player, "A");
        for (long waited = 0; waited <= LeaseBook.UNLISTED_MILLIS; waited += 5_000) {
            now.addAndGet(5_000);
            book.heartbeat("A");
        }

        assertFalse(book.claim(player, "B").isGranted());
    }

    @Test
    void aRestartedBookLearnsTheLeaseFromTheHoldersHeartbeat() {
        final Claim held = book.claim(player, "A");
        assertTrue(held.isGranted());

        // The service restarts, the server that holds the player keeps heartbeating
        final LeaseBook restarted = new LeaseBook(10_000, 5_000, now::get);
        restarted.takeOver();
        now.addAndGet(1_000);
        restarted.heartbeat("A", Map.of(player, held.getEpoch()));
        now.addAndGet(20_000);
        restarted.heartbeat("A", Map.of(player, held.getEpoch()));

        final Claim moved = restarted.claim(player, "B");
        assertFalse(moved.isGranted());
        assertEquals("A", moved.getHolder());
    }

    @Test
    void aHeartbeatThatArrivesAfterTheReleaseDoesNotBringTheLeaseBack() {
        final Claim held = book.claim(player, "A");
        assertTrue(book.release(player, "A", held.getEpoch()));

        book.heartbeat("A", Map.of(player, held.getEpoch()));

        assertTrue(book.claim(player, "B").isGranted());
    }

    @Test
    void aBookThatTookOverGrantsNoUnknownPlayerForOneLease() {
        final LeaseBook restarted = new LeaseBook(10_000, 5_000, now::get);
        restarted.takeOver();

        final Claim waiting = restarted.claim(player, "B");
        assertFalse(waiting.isGranted());
        assertNull(waiting.getHolder());

        now.addAndGet(10_000);
        assertTrue(restarted.claim(player, "B").isGranted());
    }

    @Test
    void aLeaseLearnedFromAHeartbeatGrantsHigherEpochsAfterIt() {
        final LeaseBook restarted = new LeaseBook(10_000, 5_000, now::get);
        final long epoch = now.get() + 50_000;
        restarted.heartbeat("A", Map.of(player, epoch));

        assertTrue(restarted.release(player, "A", epoch));
        assertTrue(restarted.claim(player, "B").getEpoch() > epoch);
    }

    @Test
    void epochsKeepRisingWhenTheClockDoesNot() {
        final Claim first = book.claim(player, "A");
        book.release(player, "A", first.getEpoch());
        final Claim second = book.claim(player, "A");
        assertTrue(second.getEpoch() > first.getEpoch());
    }

    @Test
    void aSecondLoginOfTheSameAccountIsRefused() {
        assertTrue(book.login(player, "Player", "proxy-1"));
        assertFalse(book.login(player, "Player", "proxy-2"));
        assertTrue(book.login(player, "Player", "proxy-1"));

        book.logout(player, "proxy-1");
        assertTrue(book.login(player, "Player", "proxy-2"));
    }

    @Test
    void onlineShowsEachPlayersProxyAndServer() {
        final UUID moving = UUID.randomUUID();
        book.login(player, "Steve", "proxy-1");
        book.login(moving, "Alex", "proxy-2");
        book.claim(player, "hub-abc");

        assertEquals(List.of(new PlayerWhereabouts(player, "Steve", "proxy-1", "hub-abc")),
                book.online().stream().filter(entry -> entry.getPlayer().equals(player)).toList());
        assertEquals(List.of(new PlayerWhereabouts(moving, "Alex", "proxy-2", null)),
                book.online().stream().filter(entry -> entry.getPlayer().equals(moving)).toList(),
                "a player between servers has no server");

        book.logout(moving, "proxy-2");
        assertEquals(1, book.online().size());
    }

    @Test
    void onlineFallsBackToTheServerTheProxyConnectedThemTo() {
        book.login(player, "Steve", "proxy-1");
        book.connected(player, "proxy-1", "spawn-abc");
        assertEquals(List.of(new PlayerWhereabouts(player, "Steve", "proxy-1", "spawn-abc")), book.online());

        final Claim lease = book.claim(player, "camp-abc");
        assertEquals("camp-abc", book.online().get(0).getServer(), "a lease names the server first");

        book.connected(player, "proxy-2", "event-abc");
        book.release(player, "camp-abc", lease.getEpoch());
        assertEquals("spawn-abc", book.online().get(0).getServer(), "a proxy the account is not on is not heard");

        book.logout(player, "proxy-1");
        book.login(player, "Steve", "proxy-1");
        assertNull(book.online().get(0).getServer(), "logging out forgets the server");
    }

    @Test
    void onlineLeavesOutPlayersOnADeadProxy() {
        book.login(player, "Steve", "proxy-1");
        now.addAndGet(5_000);
        book.proxyHeartbeat("proxy-2", List.of());
        assertTrue(book.online().isEmpty());
    }

    @Test
    void anAccountOnADeadProxyCanLogInElsewhere() {
        assertTrue(book.login(player, "Player", "proxy-1"));
        now.addAndGet(4_000);
        assertFalse(book.login(player, "Player", "proxy-2"));
        now.addAndGet(1_000);
        assertTrue(book.login(player, "Player", "proxy-2"));
    }

    @Test
    void hearingNobodyForLongerThanALeaseKeepsEveryLease() {
        book.claim(player, "A");
        now.addAndGet(30_000);
        assertFalse(book.claim(player, "B").isGranted(), "a silence the service could not see past ended a lease");

        now.addAndGet(9_000);
        book.heartbeat("A");
        now.addAndGet(9_000);
        assertFalse(book.claim(player, "B").isGranted());
    }

    @Test
    void anOwnerThatStaysSilentAfterAnOutageStillLosesThePlayer() {
        book.claim(player, "A");
        now.addAndGet(30_000);
        assertFalse(book.claim(player, "B").isGranted());
        for (int second = 0; second < 10; second++) {
            now.addAndGet(1_000);
            book.heartbeat("C");
        }
        assertTrue(book.claim(player, "B").isGranted());
    }

    @Test
    void hearingNobodyForLongerThanTheProxyTimeoutKeepsEveryAccountWhereItIs() {
        assertTrue(book.login(player, "Player", "proxy-1"));
        now.addAndGet(30_000);
        assertFalse(book.login(player, "Player", "proxy-2"));
    }

    @Test
    void aRestartedServiceLearnsTheAccountsAProxyAlreadyHas() {
        final LeaseBook restarted = new LeaseBook(10_000, 5_000, now::get);
        restarted.proxyHeartbeat("proxy-1", List.of(new PlayerWhereabouts(player, "Steve", "proxy-1", "spawn-abc")));

        assertEquals(List.of(new PlayerWhereabouts(player, "Steve", "proxy-1", "spawn-abc")), restarted.online());
        assertFalse(restarted.login(player, "Steve", "proxy-2"), "the account is bound to the proxy that has it");
    }

    @Test
    void aProxyHeartbeatLetsGoOfAnAccountItNoLongerHas() {
        book.login(player, "Steve", "proxy-1");
        now.addAndGet(5_000);
        book.proxyHeartbeat("proxy-1", List.of());

        assertTrue(book.online().isEmpty());
        assertTrue(book.login(player, "Steve", "proxy-2"));
    }

    @Test
    void aHeartbeatOlderThanALoginOrLogoutLeavesItAlone() {
        book.login(player, "Steve", "proxy-1");
        book.proxyHeartbeat("proxy-1", List.of());
        assertEquals(1, book.online().size(), "a heartbeat sent before the login does not undo it");

        book.logout(player, "proxy-1");
        book.proxyHeartbeat("proxy-1", List.of(new PlayerWhereabouts(player, "Steve", "proxy-1", null)));
        assertTrue(book.online().isEmpty(), "a heartbeat sent before the logout does not bind them again");
    }

    @Test
    void aProxyHeartbeatNeverTakesAnAccountAnotherLiveProxyHas() {
        book.login(player, "Steve", "proxy-1");
        book.proxyHeartbeat("proxy-2", List.of(new PlayerWhereabouts(player, "Steve", "proxy-2", "camp-abc")));

        assertEquals(List.of(new PlayerWhereabouts(player, "Steve", "proxy-1", null)), book.online());
    }
}
