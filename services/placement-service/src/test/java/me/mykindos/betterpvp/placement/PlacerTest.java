package me.mykindos.betterpvp.placement;

import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Deciding which server hosts a site")
class PlacerTest {

    private final AtomicLong now = new AtomicLong(1_000_000L);
    private final MemoryLeases leases = new MemoryLeases();
    private final FakePool pool = new FakePool();
    private final Map<String, Fullness> fullness = new HashMap<>();
    private final Placer placer = new Placer(leases, pool, server -> fullness.getOrDefault(server, Fullness.OPEN),
            site -> "camp", Duration.ofSeconds(60), now::get);

    /** Leases in a map, with the same write-against-what-you-read rule as the real store. */
    private static class MemoryLeases implements LeaseStore {
        final Map<String, Lease> stored = new HashMap<>();
        final Set<String> advertised = new HashSet<>();
        long revision;
        /** Thrown by every call while set, as when NATS is unreachable. */
        IOException failure;
        /** How many claims and releases another replica wins before this one's go through. */
        int claimsLost;
        int releasesLost;

        @Override
        public Optional<Lease> read(String siteId, long ownerId) throws IOException {
            if (failure != null) {
                throw failure;
            }
            return Optional.ofNullable(stored.get(siteId + "." + ownerId));
        }

        @Override
        public boolean claim(String siteId, long ownerId, String server, long placed, Lease replacing) {
            if (claimsLost > 0) {
                claimsLost--;
                return false;
            }
            final String key = siteId + "." + ownerId;
            final Lease current = stored.get(key);
            if (current != null && (replacing == null || current.getRevision() != replacing.getRevision())) {
                return false;
            }
            stored.put(key, new Lease(server, placed, ++revision));
            return true;
        }

        @Override
        public boolean release(String siteId, long ownerId, Lease current) {
            if (releasesLost > 0) {
                releasesLost--;
                return false;
            }
            final String key = siteId + "." + ownerId;
            final Lease stored = this.stored.get(key);
            if (stored == null || stored.getRevision() != current.getRevision()) {
                return false;
            }
            this.stored.remove(key);
            return true;
        }

        @Override
        public boolean isAdvertised(String siteId, long ownerId, String server) {
            return advertised.contains(siteId + "." + ownerId + "@" + server);
        }
    }

    private static class FakePool implements ServerPool {
        List<Slots> servers = new ArrayList<>();
        final List<String> allocations = new CopyOnWriteArrayList<>();
        String nextAllocation = "camp-new";
        boolean startsOnDemand;
        int started;
        /** How long reading the servers takes, as a call to Kubernetes does. */
        long readMillis;
        IOException failure;

        @Override
        public List<Slots> servers(String role) throws IOException {
            if (failure != null) {
                throw failure;
            }
            if (readMillis > 0) {
                try {
                    Thread.sleep(readMillis);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
            return servers;
        }

        @Override
        public Optional<String> allocate(String role) {
            if (nextAllocation == null) {
                return Optional.empty();
            }
            allocations.add(nextAllocation);
            return Optional.of(nextAllocation);
        }

        @Override
        public boolean startsOnDemand(String role) {
            return startsOnDemand;
        }

        @Override
        public void start(String role) {
            started++;
        }

        @Override
        public boolean allocateServer(String server) throws IOException {
            if ("broken".equals(server)) {
                throw new IOException("Kubernetes is down");
            }
            allocations.add(server);
            return servers.stream().anyMatch(slots -> slots.getServer().equals(server));
        }
    }

    @Test
    @DisplayName("a camp with no lease goes to the fullest server that still has room")
    void fillsTheFullestServerWithRoom() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5), new ServerPool.Slots("camp-b", 1),
                new ServerPool.Slots("camp-c", 0));

        final PlacementDecision decision = placer.place("camp", 42, true);

        assertEquals(PlacementMessages.PLACED, decision.getOutcome());
        assertEquals("camp-b", decision.getServer());
        assertEquals("camp-b", leases.stored.get("camp.42").getServer());
    }

    @Test
    @DisplayName("a camp server with six slots takes six camps, and the seventh goes to another server")
    void aSeventhCampGoesElsewhere() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 6));

        for (long clan = 1; clan <= 6; clan++) {
            assertEquals("camp-a", placer.place("camp", clan, true).getServer());
        }
        final PlacementDecision seventh = placer.place("camp", 7, true);

        assertEquals("camp-new", seventh.getServer());
        assertEquals(List.of("camp-new"), pool.allocations);
    }

    @Test
    @DisplayName("players leaving a server go to another of its role, never back to it")
    void placeOnRoleSkipsTheAsker() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 1), new ServerPool.Slots("camp-b", 5));

        final PlacementDecision decision = placer.placeOnRole("camp", "camp-a");

        assertEquals(PlacementMessages.PLACED, decision.getOutcome());
        assertEquals("camp-b", decision.getServer());
        assertTrue(leases.stored.isEmpty());
    }

    @Test
    @DisplayName("a live lease answers with its host")
    void liveLeaseIsHosted() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5));
        placer.place("camp", 42, true);
        pool.servers = List.of(new ServerPool.Slots("camp-b", 5));

        final PlacementDecision again = placer.place("camp", 42, true);

        assertEquals(PlacementMessages.HOSTED, again.getOutcome());
        assertEquals("camp-a", again.getServer());
    }

    @Test
    @DisplayName("with no free slots anywhere, a new server is allocated and the camp leased to it")
    void allocatesWhenFull() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 0));

        final PlacementDecision decision = placer.place("camp", 42, true);

        assertEquals(PlacementMessages.ALLOCATED, decision.getOutcome());
        assertEquals("camp-new", decision.getServer());
        assertEquals(List.of("camp-new"), pool.allocations);
        assertEquals("camp-new", leases.stored.get("camp.42").getServer());
    }

    @Test
    @DisplayName("a server's last slot is not handed out twice before it has counted the first")
    void promisedSlotsCount() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 1));

        assertEquals("camp-a", placer.place("camp", 1, true).getServer());
        assertEquals("camp-new", placer.place("camp", 2, true).getServer());
    }

    @Test
    @DisplayName("nowhere to put it says so and writes no lease")
    void unavailableWritesNothing() {
        pool.nextAllocation = null;

        final PlacementDecision decision = placer.place("camp", 42, true);

        assertEquals(PlacementMessages.UNAVAILABLE, decision.getOutcome());
        assertNull(decision.getServer());
        assertTrue(leases.stored.isEmpty());
    }

    @Test
    @DisplayName("a lease nobody renews lapses after its time and the camp can open elsewhere")
    void unrenewedLeaseLapses() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5));
        placer.place("camp", 42, true);
        pool.servers = List.of(new ServerPool.Slots("camp-b", 5));

        now.addAndGet(Duration.ofSeconds(61).toMillis());
        final PlacementDecision moved = placer.place("camp", 42, true);

        assertEquals(PlacementMessages.PLACED, moved.getOutcome());
        assertEquals("camp-b", moved.getServer());
    }

    @Test
    @DisplayName("a host advertising the camp keeps it however old the lease is")
    void advertisingRenews() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5));
        placer.place("camp", 42, true);
        leases.advertised.add("camp.42@camp-a");
        pool.servers = List.of(new ServerPool.Slots("camp-b", 5));

        now.addAndGet(Duration.ofHours(1).toMillis());

        assertEquals("camp-a", placer.place("camp", 42, true).getServer());
    }

    @Test
    @DisplayName("time spent with NATS unreachable never counts against a lease")
    void unreachableTimeDoesNotCount() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5));
        placer.place("camp", 42, true);
        pool.servers = List.of(new ServerPool.Slots("camp-b", 5));

        // NATS is down for ten minutes. No host could advertise, and nothing could be renewed.
        now.addAndGet(Duration.ofMinutes(10).toMillis());
        placer.markReachable();
        now.addAndGet(Duration.ofSeconds(30).toMillis());

        assertEquals("camp-a", placer.place("camp", 42, true).getServer(),
                "the host gets a full lease time to advertise again before anything moves");
    }

    @Test
    @DisplayName("a site that is not owned gets a server for one instance and no lease")
    void unownedSitesTakeNoLease() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5));

        final PlacementDecision decision = placer.place("dungeon", 0, false);

        assertEquals("camp-a", decision.getServer());
        assertFalse(leases.stored.containsKey("dungeon.0"));
    }

    @Test
    @DisplayName("a draining host releases its camp, which then goes to another server and never back to it")
    void releasedCampsMoveOffTheDrainingServer() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5));
        placer.place("camp", 42, true);
        leases.advertised.add("camp.42@camp-a");

        assertTrue(placer.release("camp", 42, "camp-a"));
        leases.advertised.clear();
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5), new ServerPool.Slots("camp-b", 3));

        final PlacementDecision moved = placer.place("camp", 42, true);
        assertEquals("camp-b", moved.getServer());
        assertEquals("camp-b", leases.stored.get("camp.42").getServer());
    }

    @Test
    @DisplayName("releasing a camp another server now holds leaves that lease alone")
    void releaseOnlyDropsTheReleasersLease() {
        pool.servers = List.of(new ServerPool.Slots("camp-b", 5));
        placer.place("camp", 42, true);

        assertFalse(placer.release("camp", 42, "camp-a"));
        assertEquals("camp-b", leases.stored.get("camp.42").getServer());
    }

    @Test
    @DisplayName("an answer says a server is starting only when one was started from nothing")
    void saysWhenAServerIsStarting() {
        pool.nextAllocation = null;
        assertFalse(placer.place("camp", 42, true).isStarting());

        pool.startsOnDemand = true;
        final PlacementDecision starting = placer.place("camp", 42, true);
        assertTrue(starting.isStarting());
        assertEquals(PlacementMessages.UNAVAILABLE, starting.getOutcome());

        pool.nextAllocation = "camp-new";
        assertTrue(placer.place("camp", 43, true).isStarting(), "the answer stands for a moment");
        now.addAndGet(PlacementMessages.STARTING_RETRY_MILLIS);
        assertEquals("camp-new", placer.place("camp", 43, true).getServer());

        pool.nextAllocation = null;
        pool.servers = List.of(new ServerPool.Slots("camp-a", 0));
        assertFalse(placer.place("camp", 42, true).isStarting(), "the one server is full, and no other is started");
    }

    @Test
    @DisplayName("getting ready starts a server only from nothing, and holds no lease or slot")
    void preparesByStartingFromNothing() {
        placer.prepare("camp");
        assertEquals(0, pool.started, "a fleet that keeps servers ready needs no start");

        pool.startsOnDemand = true;
        placer.prepare("camp");
        assertEquals(1, pool.started);
        assertTrue(pool.allocations.isEmpty());
        assertTrue(leases.stored.isEmpty());

        pool.servers = List.of(new ServerPool.Slots("camp-a", 1));
        placer.prepare("camp");
        assertEquals(1, pool.started, "one is running already");
        assertEquals("camp-a", placer.place("camp", 42, true).getServer(), "its last slot is still free");

        pool.failure = new IOException("Kubernetes is down");
        placer.prepare("camp");
        assertEquals(1, pool.started);
    }

    @Test
    @DisplayName("getting ready while a server is being given out never starts a second one")
    void preparesAfterAnAllocationInProgress() throws Exception {
        final CountDownLatch allocating = new CountDownLatch(1);
        final CountDownLatch finish = new CountDownLatch(1);
        final List<ServerPool.Slots> running = new CopyOnWriteArrayList<>();
        final FakePool handingOut = new FakePool() {
            @Override
            public List<Slots> servers(String role) {
                return running;
            }

            @Override
            public Optional<String> allocate(String role) {
                allocating.countDown();
                try {
                    finish.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
                running.add(new Slots("camp-new", 5));
                return Optional.of("camp-new");
            }
        };
        handingOut.startsOnDemand = true;
        final Placer busy = new Placer(leases, handingOut, server -> Fullness.OPEN, site -> "camp", Duration.ofSeconds(60), now::get);

        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            final Future<?> placing = threads.submit(() -> busy.place("camp", 42, true));
            allocating.await();
            final Future<?> preparing = threads.submit(() -> busy.prepare("camp"));
            Thread.sleep(50);
            finish.countDown();
            placing.get();
            preparing.get();
        }
        assertEquals(0, handingOut.started);
    }

    @Test
    @DisplayName("staff going to a running server have it allocated by name")
    void allocatesNamedServer() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5));

        final PlacementDecision decision = placer.allocate("camp-a");
        assertEquals(PlacementMessages.ALLOCATED, decision.getOutcome());
        assertEquals("camp-a", decision.getServer());
    }

    @Test
    @DisplayName("allocating a server that is not running, or when Kubernetes fails, is unavailable with a reason")
    void namedAllocationCanFail() {
        final PlacementDecision missing = placer.allocate("camp-z");
        assertEquals(PlacementMessages.UNAVAILABLE, missing.getOutcome());
        assertNull(missing.getServer());
        assertTrue(missing.getReason().contains("camp-z"));

        final PlacementDecision broken = placer.allocate("broken");
        assertEquals(PlacementMessages.UNAVAILABLE, broken.getOutcome());
        assertEquals("Kubernetes is down", broken.getReason());
    }

    @Test
    @DisplayName("a soft full server is passed over for a new camp")
    void softFullTakesNothingNew() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 1), new ServerPool.Slots("camp-b", 5));
        fullness.put("camp-a", Fullness.SOFT_FULL);

        assertEquals("camp-b", placer.place("camp", 42, true).getServer());
    }

    @Test
    @DisplayName("when every server is soft full, a new one is allocated")
    void allSoftFullAllocates() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5));
        fullness.put("camp-a", Fullness.SOFT_FULL);

        final PlacementDecision decision = placer.place("camp", 42, true);

        assertEquals(PlacementMessages.ALLOCATED, decision.getOutcome());
        assertEquals("camp-new", decision.getServer());
    }

    @Test
    @DisplayName("a soft full host still takes players into the camps it holds")
    void softFullHostStillHosts() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5));
        placer.place("camp", 42, true);
        fullness.put("camp-a", Fullness.SOFT_FULL);

        final PlacementDecision again = placer.place("camp", 42, true);

        assertEquals(PlacementMessages.HOSTED, again.getOutcome());
        assertEquals("camp-a", again.getServer());
    }

    @Test
    @DisplayName("a hard full host takes no players, and its camp stays leased to it")
    void hardFullHostRefuses() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5));
        placer.place("camp", 42, true);
        fullness.put("camp-a", Fullness.HARD_FULL);

        final PlacementDecision again = placer.place("camp", 42, true);

        assertEquals(PlacementMessages.UNAVAILABLE, again.getOutcome());
        assertEquals("camp-a", leases.stored.get("camp.42").getServer());
    }

    @Test
    @DisplayName("staff may go to a server however full it is")
    void namedAllocationIgnoresFullness() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5), new ServerPool.Slots("camp-b", 5));
        fullness.put("camp-a", Fullness.SOFT_FULL);
        fullness.put("camp-b", Fullness.HARD_FULL);

        assertEquals(PlacementMessages.ALLOCATED, placer.allocate("camp-a").getOutcome());
        assertEquals(PlacementMessages.ALLOCATED, placer.allocate("camp-b").getOutcome());
    }

    @Test
    @DisplayName("joins arriving at once never fill a server past its last free slot")
    void concurrentJoinsShareOneFreeSlot() throws Exception {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 1));
        pool.readMillis = 50;
        final int joins = 8;
        final CountDownLatch start = new CountDownLatch(1);
        final ExecutorService threads = Executors.newFixedThreadPool(joins);
        try {
            final List<Future<PlacementDecision>> decided = new ArrayList<>();
            for (int join = 0; join < joins; join++) {
                decided.add(threads.submit(() -> {
                    start.await();
                    return placer.place("hub", 0, false);
                }));
            }
            start.countDown();
            int onA = 0;
            for (Future<PlacementDecision> decision : decided) {
                if ("camp-a".equals(decision.get().getServer())) {
                    onA++;
                }
            }
            assertEquals(1, onA, "camp-a had one free slot");
        } finally {
            threads.shutdownNow();
        }
    }

    @Test
    @DisplayName("a server allocated for a lease another replica won is the next one used, not left idle")
    void aLostLeaseLeavesItsAllocationForTheNextPlacement() {
        final Placer racing = new Placer(new MemoryLeases() {
            private boolean lost;

            @Override
            public boolean claim(String siteId, long ownerId, String server, long placed, Lease replacing) {
                if (!lost) {
                    // The other replica writes first
                    lost = true;
                    super.claim(siteId, ownerId, "camp-other", placed, replacing);
                    return false;
                }
                return super.claim(siteId, ownerId, server, placed, replacing);
            }
        }, pool, server -> Fullness.OPEN, site -> "camp", Duration.ofSeconds(60), now::get);

        assertEquals("camp-other", racing.place("camp", 7, true).getServer());
        assertEquals(List.of("camp-new"), pool.allocations);

        // The allocated server now reports its empty slot
        pool.servers = List.of(new ServerPool.Slots("camp-new", 1));
        assertEquals("camp-new", racing.place("camp", 8, true).getServer());
        assertEquals(List.of("camp-new"), pool.allocations, "a second server was allocated beside the idle one");
    }

    @Test
    @DisplayName("a lease store that can't be reached makes placement unavailable and writes nothing")
    void unreachableStoreIsUnavailable() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5));
        leases.failure = new IOException("NATS is down");

        final PlacementDecision decision = placer.place("camp", 1, true);

        assertEquals(PlacementMessages.UNAVAILABLE, decision.getOutcome());
        assertEquals("NATS is down", decision.getReason());
        assertTrue(leases.stored.isEmpty());
    }

    @Test
    @DisplayName("a pool that can't be read makes placement on a role unavailable")
    void unreadablePoolIsUnavailable() {
        pool.failure = new IOException("Kubernetes is down");

        final PlacementDecision decision = placer.placeOnRole("camp", "spawn-1");

        assertEquals(PlacementMessages.UNAVAILABLE, decision.getOutcome());
        assertEquals("Kubernetes is down", decision.getReason());
    }

    @Test
    @DisplayName("a release the store can't take drops nothing")
    void unreachableStoreReleasesNothing() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5));
        placer.place("camp", 1, true);
        leases.failure = new IOException("NATS is down");

        assertFalse(placer.release("camp", 1, "camp-a"));

        leases.failure = null;
        assertEquals("camp-a", leases.stored.get("camp.1").getServer());
    }

    @Test
    @DisplayName("a release that loses a race reads the lease again and drops it")
    void lostReleaseRetries() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5));
        placer.place("camp", 1, true);
        leases.releasesLost = 2;

        assertTrue(placer.release("camp", 1, "camp-a"));
        assertFalse(leases.stored.containsKey("camp.1"));
    }

    @Test
    @DisplayName("a lease that keeps changing gives up, and the slots it promised go back")
    void changingLeaseGivesUp() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 1));
        leases.claimsLost = 4;

        final PlacementDecision gaveUp = placer.place("camp", 1, true);
        final PlacementDecision next = placer.place("camp", 2, true);

        assertEquals(PlacementMessages.UNAVAILABLE, gaveUp.getOutcome());
        assertEquals("the lease on camp kept changing", gaveUp.getReason());
        assertEquals(PlacementMessages.PLACED, next.getOutcome());
        assertEquals("camp-a", next.getServer(), "four lost claims took back all four promises");
    }

    @Test
    @DisplayName("a draining server takes new camps again ten minutes after its last release")
    void drainingEnds() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 5));
        placer.place("camp", 1, true);
        placer.release("camp", 1, "camp-a");
        pool.nextAllocation = null;

        assertEquals(PlacementMessages.UNAVAILABLE, placer.place("camp", 2, true).getOutcome());

        now.addAndGet(Duration.ofMinutes(10).toMillis() + 1);
        assertEquals("camp-a", placer.place("camp", 2, true).getServer());
    }

    @Test
    @DisplayName("a promised slot stops counting once the server has had time to report it")
    void promisesExpire() {
        pool.servers = List.of(new ServerPool.Slots("camp-a", 1));

        assertEquals("camp-a", placer.place("camp", 1, true).getServer());
        assertEquals(PlacementMessages.ALLOCATED, placer.place("camp", 2, true).getOutcome());

        now.addAndGet(Duration.ofSeconds(31).toMillis());
        assertEquals("camp-a", placer.place("camp", 3, true).getServer(), "the server's own count is the truth again");
    }

    @Test
    @DisplayName("a named allocation that Kubernetes refuses is unavailable")
    void brokenNamedAllocation() {
        final PlacementDecision decision = placer.allocate("broken");

        assertEquals(PlacementMessages.UNAVAILABLE, decision.getOutcome());
        assertEquals("Kubernetes is down", decision.getReason());
    }

    @Test
    @DisplayName("a pool that can't tell old versions apart has none")
    void noOutdatedServersByDefault() throws IOException {
        assertTrue(pool.outdated().isEmpty());
    }

}
