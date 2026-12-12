package me.mykindos.betterpvp.sessions.service;

import lombok.AllArgsConstructor;
import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Which server owns each player, and which proxy each account is on under which name.
 * <p>
 * A lease lasts {@code leaseMillis} past the owner's last heartbeat, so a server that stops answering loses its
 * players once that passes. Every grant gets an epoch from the clock, higher than any earlier epoch for that player,
 * so save versions taken from it stay ordered across service restarts.
 * <p>
 * Hearing from nobody for longer than a lease means this service was cut off, not that every holder died, so the
 * first message after such a silence gives every lease and proxy a fresh start before anything is decided.
 * <p>
 * Each server heartbeat lists the leases that server holds, and each proxy heartbeat lists the accounts that proxy
 * has, so a restarted service learns both again and a lost logout is undone. A heartbeat may be older than the last
 * login or logout it crosses, so a binding or departure younger than a proxy timeout is left as it is.
 * <p>
 * A server stops listing a player as soon as they leave, but saves them before it releases, so a lease its heartbeats
 * leave out is still kept for {@link #UNLISTED_MILLIS}. Past that its release was lost, and the lease is dropped.
 */
public class LeaseBook {

    /**
     * How long a lease its holder's heartbeats leave out is kept. Longer than the minute a server retries a leaving
     * player's save before it releases them.
     */
    public static final long UNLISTED_MILLIS = 90_000;

    private final long leaseMillis;
    private final long proxyTimeoutMillis;
    private final LongSupplier clock;

    private final Map<UUID, Lease> leases = new HashMap<>();
    private final Map<UUID, Long> lastEpochs = new HashMap<>();
    private final Map<UUID, String> proxies = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final Map<UUID, String> connectedTo = new HashMap<>();
    private final Map<String, Long> proxySeen = new HashMap<>();
    private final Map<UUID, Long> boundAt = new HashMap<>();
    private final Map<UUID, Departure> departures = new HashMap<>();
    private long lastHeard;
    private long graceUntil;

    public LeaseBook(long leaseMillis, long proxyTimeoutMillis, @NotNull LongSupplier clock) {
        this.leaseMillis = leaseMillis;
        this.proxyTimeoutMillis = proxyTimeoutMillis;
        this.clock = clock;
        this.lastHeard = clock.getAsLong();
    }

    /** Grants the player to {@code server} unless a live lease is held, even by {@code server} itself. */
    public synchronized @NotNull Claim claim(@NotNull UUID player, @NotNull String server) {
        final long now = hear();
        final Lease held = leases.get(player);
        if (held != null && held.expiresAt > now) {
            return Claim.held(held.server);
        }
        if (held == null && now < graceUntil) {
            return Claim.held(null);
        }

        final long epoch = Math.max(now, lastEpochs.getOrDefault(player, 0L) + 1);
        lastEpochs.put(player, epoch);
        leases.put(player, new Lease(player, server, epoch, now + leaseMillis, now));
        return Claim.granted(epoch);
    }

    /** @return whether {@code server} held the lease under {@code epoch} and gave it up */
    public synchronized boolean release(@NotNull UUID player, @NotNull String server, long epoch) {
        hear();
        final Lease held = leases.get(player);
        if (held == null || held.epoch != epoch || !held.server.equals(server)) {
            return false;
        }
        leases.remove(player);
        return true;
    }

    /** Keeps every lease {@code server} holds alive, for a heartbeat that does not list them. */
    public synchronized void heartbeat(@NotNull String server) {
        final long expiresAt = hear() + leaseMillis;
        for (Lease lease : leases.values()) {
            if (lease.server.equals(server)) {
                lease.expiresAt = expiresAt;
            }
        }
    }

    /**
     * Keeps alive every lease {@code server} holds, drops those it has left out for {@link #UNLISTED_MILLIS}, and takes
     * back any lease it lists that this book does not know. A listed lease is only taken back under an epoch newer than
     * any this book granted for that player, so a heartbeat that arrives after its release cannot bring the lease back.
     */
    public synchronized void heartbeat(@NotNull String server, @NotNull Map<UUID, Long> held) {
        final long now = hear();
        final long expiresAt = now + leaseMillis;
        leases.values().removeIf(lease -> {
            if (!lease.server.equals(server)) {
                return false;
            }
            if (held.containsKey(lease.player)) {
                lease.listedAt = now;
            } else if (now - lease.listedAt >= UNLISTED_MILLIS) {
                return true;
            }
            lease.expiresAt = expiresAt;
            return false;
        });
        held.forEach((player, epoch) -> {
            if (!leases.containsKey(player) && epoch > lastEpochs.getOrDefault(player, 0L)) {
                lastEpochs.put(player, epoch);
                leases.put(player, new Lease(player, server, epoch, expiresAt, now));
            }
        });
    }

    /**
     * Marks this book as taking over from an earlier service instance whose leases it never saw. For one lease it
     * grants nobody a player it has not heard of, since a live holder heartbeats within that time.
     */
    public synchronized void takeOver() {
        graceUntil = clock.getAsLong() + leaseMillis;
    }

    /** @return whether the account may join through {@code proxy}, binding it there when it may */
    public synchronized boolean login(@NotNull UUID player, @NotNull String name, @NotNull String proxy) {
        final long now = hear();
        proxySeen.put(proxy, now);
        final String bound = proxies.get(player);
        if (bound != null && !bound.equals(proxy) && now - proxySeen.getOrDefault(bound, 0L) < proxyTimeoutMillis) {
            return false;
        }
        bind(player, name, proxy, now);
        return true;
    }

    public synchronized void logout(@NotNull UUID player, @NotNull String proxy) {
        final long now = hear();
        proxySeen.put(proxy, now);
        unbind(player, proxy, now);
    }

    /** Records the server the proxy holding the account connected it to. */
    public synchronized void connected(@NotNull UUID player, @NotNull String proxy, @NotNull String server) {
        proxySeen.put(proxy, hear());
        if (proxy.equals(proxies.get(player))) {
            connectedTo.put(player, server);
        }
    }

    /**
     * Everyone bound to a live proxy, with the server holding their lease, or else the server their proxy last
     * connected them to.
     */
    public synchronized @NotNull List<PlayerWhereabouts> online() {
        final long now = hear();
        final List<PlayerWhereabouts> online = new ArrayList<>();
        proxies.forEach((player, proxy) -> {
            if (now - proxySeen.getOrDefault(proxy, 0L) >= proxyTimeoutMillis) {
                return;
            }
            final Lease lease = leases.get(player);
            final String server = lease != null && lease.expiresAt > now ? lease.server : connectedTo.get(player);
            online.add(new PlayerWhereabouts(player, names.getOrDefault(player, player.toString()), proxy, server));
        });
        return online;
    }

    /** Keeps {@code proxy} live and makes its bound accounts the ones it says it has. */
    public synchronized void proxyHeartbeat(@NotNull String proxy, @NotNull List<PlayerWhereabouts> players) {
        final long now = hear();
        proxySeen.put(proxy, now);
        departures.values().removeIf(departure -> now - departure.at >= proxyTimeoutMillis);

        final Set<UUID> listed = new HashSet<>();
        for (PlayerWhereabouts entry : players) {
            final UUID player = entry.getPlayer();
            listed.add(player);
            final String bound = proxies.get(player);
            if (bound == null) {
                final Departure departure = departures.get(player);
                if (departure != null && departure.proxy.equals(proxy)) {
                    continue;
                }
                bind(player, entry.getName(), proxy, now);
            } else if (!bound.equals(proxy)) {
                continue;
            }
            if (entry.getServer() != null) {
                connectedTo.put(player, entry.getServer());
            }
        }

        final List<UUID> gone = new ArrayList<>();
        proxies.forEach((player, bound) -> {
            if (bound.equals(proxy) && !listed.contains(player)
                    && now - boundAt.getOrDefault(player, 0L) >= proxyTimeoutMillis) {
                gone.add(player);
            }
        });
        gone.forEach(player -> unbind(player, proxy, now));
    }

    private void bind(@NotNull UUID player, @NotNull String name, @NotNull String proxy, long now) {
        proxies.put(player, proxy);
        names.put(player, name);
        boundAt.put(player, now);
        departures.remove(player);
    }

    private void unbind(@NotNull UUID player, @NotNull String proxy, long now) {
        if (proxies.remove(player, proxy)) {
            names.remove(player);
            connectedTo.remove(player);
            boundAt.remove(player);
            departures.put(player, new Departure(proxy, now));
        }
    }

    /** @return the time now, after restarting every lease and proxy if nothing was heard for longer than they last */
    private long hear() {
        final long now = clock.getAsLong();
        if (now - lastHeard > leaseMillis) {
            for (Lease lease : leases.values()) {
                lease.expiresAt = Math.max(lease.expiresAt, now + leaseMillis);
                lease.listedAt = now;
            }
        }
        if (now - lastHeard > proxyTimeoutMillis) {
            proxySeen.replaceAll((proxy, seen) -> now);
        }
        lastHeard = now;
        return now;
    }

    @AllArgsConstructor
    private static final class Departure {
        private final String proxy;
        private final long at;
    }

    @AllArgsConstructor
    private static final class Lease {
        private final UUID player;
        private final String server;
        private final long epoch;
        private long expiresAt;
        /** When its holder last listed it, or when it was granted. */
        private long listedAt;
    }
}
