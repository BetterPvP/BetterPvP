package me.mykindos.betterpvp.placement;

import lombok.extern.java.Log;
import me.mykindos.betterpvp.network.protocol.DirectoryKeys;
import me.mykindos.betterpvp.network.protocol.PlacementMessages;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.logging.Level;

/**
 * Decides which server hosts a site.
 * <p>
 * An owned site keeps the server its lease names while the lease is live. Otherwise it goes to the fullest running
 * server that still has a free slot, and failing that to a newly allocated one. The lease is written against the
 * revision read, so two decisions for the same site, here or on another Placement replica, settle on one server.
 * <p>
 * A lease is live while its host advertises the site, or for {@code leaseTtl} after the later of when it was written
 * and when NATS last became reachable. Time spent with NATS unreachable therefore never counts against a lease.
 * <p>
 * A host that releases a lease is draining, so it is given nothing new for the next ten minutes.
 * <p>
 * A server that is soft full is given nothing new either, and a site on a server that is hard full is unavailable until
 * the server recovers. When every server of a role is full, a new one is allocated.
 */
@Log
public class Placer {

    /**
     * How long "it is starting" stands for everyone else asking, before Kubernetes is asked again. Under the time between
     * one player's asks, so the first ask after a server is up finds it.
     */
    private static final long STARTING_ANSWER_MILLIS = 400;

    private final LeaseStore leases;
    private final ServerPool pool;
    private final ServerLoads loads;
    private final Function<String, String> roleOf;
    private final Duration leaseTtl;
    private final LongSupplier clock;

    private final Map<String, Object> locks = new ConcurrentHashMap<>();

    /** One per role, so two decisions never both read the same free slot or both allocate a spare. */
    private final Map<String, Object> choosing = new ConcurrentHashMap<>();

    /** Sites handed to a server that has not had time to count them yet, so its free slots read too high. */
    private final Map<String, Deque<Long>> promised = new ConcurrentHashMap<>();

    /** Servers that released a lease because they are draining, with when they did. */
    private final Map<String, Long> draining = new ConcurrentHashMap<>();

    /** When each role last answered that a server is starting. Everyone waiting for it asks again and again. */
    private final Map<String, Long> starting = new ConcurrentHashMap<>();

    private volatile long reachableSince;

    /**
     * @param roleOf the server role a site runs on
     * @param clock  epoch milliseconds
     */
    public Placer(LeaseStore leases, ServerPool pool, ServerLoads loads, Function<String, String> roleOf,
                  Duration leaseTtl, LongSupplier clock) {
        this.leases = leases;
        this.pool = pool;
        this.loads = loads;
        this.roleOf = roleOf;
        this.leaseTtl = leaseTtl;
        this.clock = clock;
        this.reachableSince = clock.getAsLong();
    }

    /** Restarts every lease's clock, called whenever the connection to NATS comes back. */
    public void markReachable() {
        reachableSince = clock.getAsLong();
    }

    public PlacementDecision place(String siteId, long ownerId, boolean owned) {
        try {
            if (!owned) {
                return choose(roleOf.apply(siteId), "");
            }

            // One decision per site at a time here, so two asks never both allocate a server.
            synchronized (locks.computeIfAbsent(DirectoryKeys.site(siteId, ownerId), key -> new Object())) {
                return placeOwned(siteId, ownerId);
            }
        } catch (IOException exception) {
            log.log(Level.WARNING, "Could not place " + siteId + " for owner " + ownerId, exception);
            return PlacementDecision.unavailable(exception.getMessage());
        }
    }

    /** A server of {@code role} for players leaving {@code asker}, never {@code asker} itself. */
    public PlacementDecision placeOnRole(String role, String asker) {
        try {
            return choose(role, asker);
        } catch (IOException exception) {
            log.log(Level.WARNING, "Could not place on role " + role, exception);
            return PlacementDecision.unavailable(exception.getMessage());
        }
    }

    /**
     * Starts a server for players who will ask for a place at {@code siteId} later. Gives out no slot and writes no
     * lease, because the players can still turn back.
     */
    public void prepare(String siteId) {
        final String role = roleOf.apply(siteId);
        try {
            // Giving a server out also puts its fleet back to zero, so a start in the middle of that would add a second
            synchronized (choosing.computeIfAbsent(role, key -> new Object())) {
                if (pool.startsOnDemand(role) && pool.servers(role).isEmpty()) {
                    pool.start(role);
                }
            }
        } catch (IOException exception) {
            log.log(Level.WARNING, "Could not start a " + role + " server ahead of time", exception);
        }
    }

    /**
     * Drops the lease on a site if it still names {@code server}, and gives that server nothing new while it drains.
     *
     * @return whether a lease naming {@code server} was dropped
     */
    public boolean release(String siteId, long ownerId, String server) {
        draining.put(server, clock.getAsLong());
        try {
            synchronized (locks.computeIfAbsent(DirectoryKeys.site(siteId, ownerId), key -> new Object())) {
                for (int attempt = 0; attempt < 4; attempt++) {
                    final Optional<Lease> current = leases.read(siteId, ownerId);
                    if (current.isEmpty() || !current.get().getServer().equals(server)) {
                        return false;
                    }
                    if (leases.release(siteId, ownerId, current.get())) {
                        return true;
                    }
                }
            }
        } catch (IOException exception) {
            log.log(Level.WARNING, "Could not release " + siteId + " for owner " + ownerId, exception);
        }
        return false;
    }

    /**
     * Allocates a server staff are going to, so its fleet never removes it under them. Staff go however full it is.
     */
    public PlacementDecision allocate(String server) {
        try {
            return pool.allocateServer(server)
                    ? PlacementDecision.of(PlacementMessages.ALLOCATED, server)
                    : PlacementDecision.unavailable("no running server is named " + server);
        } catch (IOException exception) {
            log.log(Level.WARNING, "Could not allocate " + server, exception);
            return PlacementDecision.unavailable(exception.getMessage());
        }
    }

    private PlacementDecision placeOwned(String siteId, long ownerId) throws IOException {
        for (int attempt = 0; attempt < 4; attempt++) {
            final Optional<Lease> current = leases.read(siteId, ownerId);
            if (current.isPresent() && isLive(current.get(), siteId, ownerId)) {
                final String host = current.get().getServer();
                if (loads.fullness(host) == Fullness.HARD_FULL) {
                    return PlacementDecision.unavailable(host + " is too busy to take players");
                }
                return PlacementDecision.of(PlacementMessages.HOSTED, host);
            }

            final PlacementDecision chosen = choose(roleOf.apply(siteId), "");
            if (!chosen.isPlaced()) {
                return chosen;
            }

            if (leases.claim(siteId, ownerId, chosen.getServer(), clock.getAsLong(), current.orElse(null))) {
                return chosen;
            }
            // Another replica wrote first. Reading again finds its lease and answers with that host. The slot
            // promised here goes unused, so it is taken back and a server allocated for it is the next one filled.
            unpromise(chosen.getServer());
        }
        return PlacementDecision.unavailable("the lease on " + siteId + " kept changing");
    }

    private boolean isLive(Lease lease, String siteId, long ownerId) throws IOException {
        if (leases.isAdvertised(siteId, ownerId, lease.getServer())) {
            return true;
        }
        final long since = Math.max(lease.getPlaced(), reachableSince);
        return clock.getAsLong() - since <= leaseTtl.toMillis();
    }

    private PlacementDecision choose(String role, String excluded) throws IOException {
        synchronized (choosing.computeIfAbsent(role, key -> new Object())) {
            return chooseOne(role, excluded);
        }
    }

    private PlacementDecision chooseOne(String role, String excluded) throws IOException {
        if (clock.getAsLong() - starting.getOrDefault(role, 0L) < STARTING_ANSWER_MILLIS) {
            return PlacementDecision.starting(role);
        }
        final List<ServerPool.Slots> servers = pool.servers(role);
        final Optional<ServerPool.Slots> roomiest = servers.stream()
                .filter(slots -> !slots.getServer().equals(excluded))
                .filter(slots -> free(slots) > 0)
                .filter(slots -> !isDraining(slots.getServer()))
                .filter(slots -> loads.fullness(slots.getServer()) == Fullness.OPEN)
                // The fullest with room first, so servers fill up and empty ones can be given back.
                .min(Comparator.comparingInt(this::free));
        if (roomiest.isPresent()) {
            promise(roomiest.get().getServer());
            return PlacementDecision.of(PlacementMessages.PLACED, roomiest.get().getServer());
        }

        final Optional<String> allocated = pool.allocate(role);
        if (allocated.isEmpty()) {
            // A fleet that starts servers on demand keeps to one, so while one runs without room no other comes.
            if (servers.isEmpty() && pool.startsOnDemand(role)) {
                starting.put(role, clock.getAsLong());
                return PlacementDecision.starting(role);
            }
            return PlacementDecision.unavailable("no " + role + " server could be allocated");
        }
        promise(allocated.get());
        return PlacementDecision.of(PlacementMessages.ALLOCATED, allocated.get());
    }

    private boolean isDraining(String server) {
        final Long since = draining.get(server);
        if (since == null) {
            return false;
        }
        if (clock.getAsLong() - since > Duration.ofMinutes(10).toMillis()) {
            draining.remove(server);
            return false;
        }
        return true;
    }

    private int free(ServerPool.Slots slots) {
        return slots.getFree() - promisedTo(slots.getServer());
    }

    private void promise(String server) {
        final Deque<Long> times = promised.computeIfAbsent(server, key -> new ArrayDeque<>());
        synchronized (times) {
            times.addLast(clock.getAsLong());
        }
    }

    private void unpromise(String server) {
        final Deque<Long> times = promised.get(server);
        if (times != null) {
            synchronized (times) {
                times.pollLast();
            }
        }
    }

    private int promisedTo(String server) {
        final Deque<Long> times = promised.get(server);
        if (times == null) {
            return 0;
        }

        // A server reports what it opened within a heartbeat or two, after which its own count is the truth.
        final long cutoff = clock.getAsLong() - Duration.ofSeconds(30).toMillis();
        synchronized (times) {
            while (!times.isEmpty() && times.peekFirst() < cutoff) {
                times.pollFirst();
            }
            return times.size();
        }
    }
}
