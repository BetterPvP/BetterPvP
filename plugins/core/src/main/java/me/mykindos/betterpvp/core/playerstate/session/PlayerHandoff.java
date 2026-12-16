package me.mykindos.betterpvp.core.playerstate.session;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.core.playerstate.PlayerState;
import me.mykindos.betterpvp.core.playerstate.PlayerStateCapture;
import me.mykindos.betterpvp.core.playerstate.PlayerStateStore;
import me.mykindos.betterpvp.sessions.SessionProtocol;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Moves a player's state onto this server when they arrive and off it when they leave.
 * <p>
 * Arriving claims the player, fences the stored state at the lease's first version so the previous owner can no
 * longer save, then loads it. Leaving writes whatever else the server still holds unsaved for the player, saves and
 * then releases, and while the save cannot reach the store it is retried for up to a minute with the player still held,
 * so the next server waits for it. Every save under a lease uses a
 * higher version than
 * the last, and a newer lease's versions outrank an older one's, so a stale server's save is always rejected.
 * <p>
 * A player is connected to the next server before they quit this one, so when the next server claims them this one
 * hands them over: it saves and releases straight away, and their quit later does nothing. If they are still here a while
 * after that, the move failed and they are reclaimed.
 */
@CustomLog
@Singleton
public class PlayerHandoff {

    private final PlayerLeases leases;
    private final PlayerStateStore store;
    private final PlayerStateCapture capture;
    private final PlayerDataFlush flush;
    private final LongSupplier clock;

    private final Map<UUID, Ownership> owned = new ConcurrentHashMap<>();
    private final Map<UUID, PlayerState> arriving = new ConcurrentHashMap<>();
    private final Set<UUID> handedOver = ConcurrentHashMap.newKeySet();

    @Inject
    public PlayerHandoff(@NotNull PlayerLeases leases, @NotNull PlayerStateStore store,
                         @NotNull PlayerStateCapture capture, @NotNull PlayerDataFlush flush) {
        this(leases, store, capture, flush, System::currentTimeMillis);
    }

    /** @param clock the time claims are aged by */
    PlayerHandoff(@NotNull PlayerLeases leases, @NotNull PlayerStateStore store, @NotNull PlayerStateCapture capture,
                  @NotNull PlayerDataFlush flush, @NotNull LongSupplier clock) {
        this.clock = clock;
        this.leases = leases;
        this.store = store;
        this.capture = capture;
        this.flush = flush;
    }

    public boolean isActive() {
        return leases.isActive();
    }

    /**
     * Claims and loads the player before they join. Safe off the main thread.
     *
     * @return whether this server now owns the player
     */
    public @NotNull CompletableFuture<Boolean> arrive(@NotNull UUID player, @NotNull Duration wait) {
        return leases.claim(player, wait).thenCompose(epoch -> {
            if (epoch.isEmpty()) {
                return CompletableFuture.completedFuture(false);
            }

            final long fence = SessionProtocol.firstVersion(epoch.getAsLong());
            // Reading the player's data and loading their state each only need the fence, so they run together
            return store.fence(player, fence)
                    .thenCompose(ignored -> flush.arrived(player, epoch.getAsLong())
                            .thenCombine(store.load(player), (read, state) -> state))
                    .thenApply(state -> {
                        owned.put(player, new Ownership(epoch.getAsLong(), new AtomicLong(fence), clock.getAsLong()));
                        state.ifPresent(loaded -> arriving.put(player, loaded));
                        return true;
                    })
                    .whenComplete((ignored, failure) -> {
                        if (failure != null) {
                            release(player, epoch.getAsLong());
                        }
                    });
        });
    }

    /** Puts the loaded state onto the player as they join. Main thread. */
    public void join(@NotNull Player player) {
        final PlayerState state = arriving.remove(player.getUniqueId());
        if (state != null) {
            capture.apply(player, state);
        }
    }

    /** Leaves an arriving player where they spawn rather than at their stored position, for one placed at login. */
    public void keepSpawn(@NotNull UUID player) {
        arriving.computeIfPresent(player, (id, state) -> state.toBuilder().position(null).build());
    }

    /**
     * Saves the player without giving them up. Captures on the calling thread, so call it on the main thread.
     *
     * @return whether the save was accepted
     */
    public @NotNull CompletableFuture<Boolean> save(@NotNull Player player) {
        final Ownership ownership = owned.get(player.getUniqueId());
        if (ownership == null) {
            return CompletableFuture.completedFuture(false);
        }
        return store.save(capture.capture(player, ownership.nextVersion()));
    }

    /** Saves the player and releases them so the next server can claim them. Captures on the calling thread. */
    public @NotNull CompletableFuture<Void> leave(@NotNull Player player) {
        final UUID id = player.getUniqueId();
        arriving.remove(id);
        final Ownership ownership = owned.remove(id);
        if (ownership == null) {
            return CompletableFuture.completedFuture(null);
        }

        final PlayerState state = capture.capture(player, ownership.nextVersion());
        final long giveUpAt = System.currentTimeMillis() + Duration.ofMinutes(1).toMillis();
        return flushed(id, player.getName(), giveUpAt)
                .thenCompose(ignored -> saveOnTheWayOut(state, player.getName(), giveUpAt))
                .thenCompose(saved -> {
                    if (!saved) {
                        log.warn("The save of {} on the way out was stale and was not kept", player.getName()).submit();
                    }
                    return release(id, ownership.getEpoch());
                })
                .thenAccept(released -> {
                    if (!released) {
                        log.warn("{} was no longer owned by this server when released", player.getName()).submit();
                    }
                });
    }

    /** Saves and releases the player for the server claiming them. Captures on the calling thread. */
    public @NotNull CompletableFuture<Void> handOver(@NotNull Player player) {
        if (!owned.containsKey(player.getUniqueId())) {
            return CompletableFuture.completedFuture(null);
        }
        handedOver.add(player.getUniqueId());
        return leave(player);
    }

    /**
     * Saves and releases the player as they quit, unless they were handed over, which a reconnect to this same server
     * relies on: the new connection owns them by the time the old one quits.
     */
    public @NotNull CompletableFuture<Void> quit(@NotNull Player player) {
        if (handedOver.remove(player.getUniqueId())) {
            return CompletableFuture.completedFuture(null);
        }
        return leave(player);
    }

    /**
     * Owns a handed-over player again, keeping the state they have, once their move has failed and they are still here.
     *
     * @return whether this server owns them, false when another server kept them
     */
    public @NotNull CompletableFuture<Boolean> reclaim(@NotNull Player player, @NotNull Duration wait) {
        final UUID id = player.getUniqueId();
        if (!handedOver.contains(id)) {
            return CompletableFuture.completedFuture(owned.containsKey(id));
        }
        return leases.claim(id, wait).thenCompose(epoch -> {
            if (epoch.isEmpty()) {
                return CompletableFuture.completedFuture(false);
            }
            final long fence = SessionProtocol.firstVersion(epoch.getAsLong());
            return store.fence(id, fence).thenCompose(ignored -> flush.arrived(id, epoch.getAsLong())).thenApply(ignored -> {
                handedOver.remove(id);
                owned.put(id, new Ownership(epoch.getAsLong(), new AtomicLong(fence), clock.getAsLong()));
                return true;
            }).whenComplete((ignored, failure) -> {
                if (failure != null) {
                    release(id, epoch.getAsLong());
                }
            });
        });
    }

    /** Calls {@code listener}, on any thread, with each player this server holds while another server claims them. */
    public void onWanted(@NotNull Consumer<UUID> listener) {
        leases.onWanted(listener);
    }

    /**
     * Writes what the player has unsaved, trying again until it lands, since a failed write keeps it queued. Gives up
     * at {@code giveUpAt}, so a stuck database cannot hold the player forever.
     */
    private @NotNull CompletableFuture<Void> flushed(@NotNull UUID id, @NotNull String name, long giveUpAt) {
        return flush.flush(id)
                .orTimeout(10, TimeUnit.SECONDS)
                .handle((ignored, failure) -> {
                    if (failure == null) {
                        return CompletableFuture.<Void>completedFuture(null);
                    }
                    if (System.currentTimeMillis() > giveUpAt) {
                        log.error("Could not write everything {} had unsaved, releasing them without it", name, failure).submit();
                        return CompletableFuture.<Void>completedFuture(null);
                    }
                    log.warn("Could not write everything {} had unsaved, trying again", name).submit();
                    return CompletableFuture.supplyAsync(() -> null, CompletableFuture.delayedExecutor(1, TimeUnit.SECONDS))
                            .thenCompose(unused -> flushed(id, name, giveUpAt));
                })
                .thenCompose(next -> next);
    }

    /** Saves until the store answers, so a store outage delays the release instead of losing the state. */
    private @NotNull CompletableFuture<Boolean> saveOnTheWayOut(@NotNull PlayerState state, @NotNull String name,
                                                                long giveUpAt) {
        return store.save(state)
                .handle((saved, failure) -> {
                    if (failure == null) {
                        return CompletableFuture.completedFuture(saved);
                    }
                    if (System.currentTimeMillis() > giveUpAt) {
                        log.error("Could not save {} on the way out, releasing them with their last save", name, failure).submit();
                        return CompletableFuture.completedFuture(false);
                    }
                    log.warn("Could not save {} on the way out, trying again", name).submit();
                    // The same version again, so a save that did land the first time is not written twice
                    return CompletableFuture.supplyAsync(() -> null, CompletableFuture.delayedExecutor(1, TimeUnit.SECONDS))
                            .thenCompose(unused -> saveOnTheWayOut(state, name, giveUpAt));
                })
                .thenCompose(next -> next);
    }

    /** Releases players that were claimed but never joined within {@code grace}, without saving them. */
    public void releaseAbandoned(@NotNull Set<UUID> online, @NotNull Duration grace) {
        final long cutoff = clock.getAsLong() - grace.toMillis();
        owned.forEach((id, ownership) -> {
            if (!online.contains(id) && ownership.getClaimedAt() < cutoff && owned.remove(id, ownership)) {
                arriving.remove(id);
                release(id, ownership.getEpoch());
            }
        });
    }

    /**
     * Releases players claimed two minutes ago who never joined. A player only counts as online once their client is
     * configured, and a resource pack download can take longer than a minute.
     */
    public void releaseAbandoned(@NotNull Set<UUID> online) {
        releaseAbandoned(online, Duration.ofMinutes(2));
    }

    /**
     * Releases a player this server claimed and who has not joined, because another server is claiming them, so it
     * does not wait out the claim.
     *
     * @return whether the player was claimed here and not yet joined
     */
    public boolean releaseUnjoined(@NotNull UUID id) {
        final Ownership ownership = owned.get(id);
        if (ownership == null || !owned.remove(id, ownership)) {
            return false;
        }
        arriving.remove(id);
        release(id, ownership.getEpoch());
        return true;
    }

    /** Gives the player up, and tells the data flushes this server no longer holds them. */
    private @NotNull CompletableFuture<Boolean> release(@NotNull UUID id, long epoch) {
        flush.released(id, epoch);
        return leases.release(id, epoch);
    }

    public @NotNull Set<UUID> owned() {
        return Set.copyOf(owned.keySet());
    }

    public void heartbeat() {
        final Map<UUID, Long> held = new HashMap<>();
        owned.forEach((id, ownership) -> held.put(id, ownership.getEpoch()));
        leases.heartbeat(held);
    }

    @Getter
    @RequiredArgsConstructor
    private static final class Ownership {
        private final long epoch;
        private final AtomicLong lastVersion;
        private final long claimedAt;

        long nextVersion() {
            return lastVersion.incrementAndGet();
        }
    }
}
