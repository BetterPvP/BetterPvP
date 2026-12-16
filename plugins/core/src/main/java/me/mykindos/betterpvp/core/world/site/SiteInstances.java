package me.mykindos.betterpvp.core.world.site;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.framework.events.ServerStartEvent;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Every live instance on this server, and the one way to get one. {@link #locate(SiteKey, Party)} answers "where does
 * this party go?" for any kind of site, provisioning, waking or overflowing as the site's policy requires.
 */
@CustomLog
@Singleton
public class SiteInstances implements Listener {

    private final SiteInstanceIndex instances = new SiteInstanceIndex();
    private final CompletableFuture<Void> recovered = new CompletableFuture<>();
    private final SiteRegistry registry;
    private final SiteRecovery recovery;
    private final SiteRetirement retirement;
    private final SiteOpening opening;
    private final SiteOpenTimer timer;
    private final ServerRole role;

    @Inject
    SiteInstances(@NotNull SiteRegistry registry, @NotNull SiteWorlds worlds, @NotNull SiteInstanceStore store,
                  @NotNull SiteRecovery recovery, @NotNull SiteOwners owners, @NotNull SiteOpenTimer timer,
                  @NotNull RoleGate roles) {
        this.registry = registry;
        this.recovery = recovery;
        this.retirement = new SiteRetirement(instances, registry, worlds, store, roles.getRole());
        this.role = roles.getRole();
        this.timer = timer;
        this.opening = new SiteOpening(instances, worlds, store, owners, timer);
    }

    /**
     * Completes once the previous run has been reconciled and orphaned folders swept. Anything that provisions worlds
     * at startup chains onto this so it never writes into a folder the sweep is still deciding about.
     */
    public @NotNull CompletableFuture<Void> whenRecovered() {
        return recovered;
    }

    @EventHandler
    public void onServerStart(@NotNull ServerStartEvent event) {
        recovery.recover()
                .thenAccept(survivors -> survivors.forEach(instances::put))
                .whenComplete((unused, ex) -> {
                    if (ex != null) {
                        log.error("Site recovery failed", ex).submit();
                    }
                    recovered.complete(null);
                    refill();
                });
    }

    /** The first and last listeners of a world's load event bracket the content installed into it. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onWorldLoadStart(@NotNull WorldLoadEvent event) {
        timer.loadStarted(event.getWorld().getName());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldLoadEnd(@NotNull WorldLoadEvent event) {
        timer.loadFinished(event.getWorld().getName());
    }

    /**
     * Finds the instance a whole party should travel to, in a fixed order: an existing instance that admits them, a
     * dormant one to wake, a new one if the site may grow, and failing all of that the site's fallback. The party is
     * counted as occupants from here on, so a second party asking at the same moment sees them.
     */
    public @NotNull CompletableFuture<SiteInstance> locate(@NotNull SiteKey key, @NotNull Party party) {
        return locate(key, party, new HashSet<>());
    }

    /** Releases a reservation made by {@link #locate} for a journey that never happened. */
    public void abandon(@NotNull SiteInstance instance, @NotNull Party party) {
        party.getMembers().forEach(instance::removeOccupant);
    }

    public @NotNull Optional<SiteInstance> find(@NotNull UUID id) {
        return instances.find(id);
    }

    public @NotNull Optional<SiteInstance> byWorld(@NotNull String worldName) {
        return instances.byWorld(worldName);
    }

    /** The instance a player is counted as occupying, which is the only record of where a traveller went. */
    public @NotNull Optional<SiteInstance> byOccupant(@NotNull UUID player) {
        return instances.byOccupant(player);
    }

    public @NotNull Collection<SiteInstance> all() {
        return instances.all();
    }

    public @NotNull List<SiteInstance> forKey(@NotNull SiteKey key) {
        return instances.forKey(key);
    }

    /**
     * Resolves a prefix against every live instance id, case-insensitively. Callers decide how to handle an empty (no
     * match) or multi-element (ambiguous) result.
     */
    public @NotNull List<SiteInstance> matchIdPrefix(@NotNull String prefix) {
        return instances.matchIdPrefix(prefix);
    }

    public void enter(@NotNull SiteInstance instance, @NotNull UUID player) {
        instance.addOccupant(player);
    }

    public void exit(@NotNull SiteInstance instance, @NotNull UUID player) {
        instance.removeOccupant(player);
    }

    /**
     * Unloads an instance's world but keeps its folder, so it can be woken by the next party to ask for it. Only
     * meaningful for a site whose world survives being empty.
     */
    public @NotNull CompletableFuture<Void> sleep(@NotNull UUID id) {
        return retirement.sleep(id);
    }

    /**
     * Closes an instance's world and stops holding it here, without destroying anything, so another server can open
     * it. {@link SiteInstanceHandoffEvent} fires once the world is closed and its futures have finished, which is
     * where an owner's record is written down for the server taking over.
     */
    public @NotNull CompletableFuture<Void> handOff(@NotNull UUID id) {
        return retirement.handOff(id);
    }

    /** Equivalent to {@link #release(UUID, boolean)} with {@code force} unset. */
    public @NotNull CompletableFuture<Void> release(@NotNull UUID id) {
        return release(id, false);
    }

    /**
     * Destroys an instance's world and drops it from the registry. Refuses while it still has occupants unless
     * {@code force} is set.
     */
    public @NotNull CompletableFuture<Void> release(@NotNull UUID id, boolean force) {
        return retirement.release(id, force);
    }

    /**
     * Provisions each site up to the number of instances this server's role keeps ready ahead of demand, so a party
     * arriving at a pooled site walks into a world that already exists rather than waiting on a clone.
     */
    public synchronized void refill() {
        for (Site site : registry.all()) {
            final SiteKey key = site.key();
            final int ready = site.getPolicy().readyOn(role);
            if (key.isOwned() || ready <= 0) {
                continue;
            }

            // provision() registers the instance before its world exists, so the count below is accurate
            // immediately and a second pass never doubles up on one that is still being cloned.
            for (int missing = ready - forKey(key).size(); missing > 0; missing--) {
                opening.provision(site, key, null).exceptionally(ex -> {
                    log.warn("Failed to provision instance for site {}", key, ex).submit();
                    return null;
                });
            }
        }
    }

    /**
     * Retires instances that have sat empty past their site's grace period, destroying the ones whose worlds are
     * disposable and unloading the ones worth keeping. Instances a site holds ready are left alone.
     */
    @UpdateEvent(delay = 10_000L)
    public void retireEmptyInstances() {
        retirement.retireEmpty(System.currentTimeMillis());
        refill();
    }

    /** Decides one caller at a time, so two callers never both see room for a new instance. */
    private synchronized @NotNull CompletableFuture<SiteInstance> locate(@NotNull SiteKey key, @NotNull Party party,
                                                                         @NotNull Set<String> visited) {
        final Optional<Site> found = registry.get(key.getSiteId());
        if (found.isEmpty()) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("No such site: " + key));
        }

        final Site site = found.get();
        if (!visited.add(site.getId())) {
            return CompletableFuture.failedFuture(new IllegalStateException("Site fallbacks loop through " + site.getId()));
        }

        final SitePolicy policy = site.getPolicy();
        final List<SiteInstance> live = forKey(key);

        final List<SiteInstance> ready = live.stream()
                .filter(instance -> instance.getState() == SiteInstance.State.READY)
                .filter(instance -> hasRoom(instance, policy, party))
                .filter(instance -> policy.getAdmission().admits(key, instance.getOccupants(), party))
                .toList();

        if (!ready.isEmpty()) {
            final int chosen = policy.getSelection().select(ready.stream().map(instance -> instance.getOccupants().size()).toList());
            return CompletableFuture.completedFuture(reserve(ready.get(chosen), party));
        }

        final Optional<SiteInstance> opened = live.stream()
                .filter(instance -> instance.getState() == SiteInstance.State.PROVISIONING)
                .filter(instance -> opening.inProgress(instance.getId()).isPresent())
                .filter(instance -> hasRoom(instance, policy, party))
                .filter(instance -> policy.getAdmission().admits(key, instance.getOccupants(), party))
                .findFirst();

        if (opened.isPresent()) {
            reserve(opened.get(), party);
            return releaseOnFailure(opened.get(), party, opening.inProgress(opened.get().getId()).orElseThrow());
        }

        final Optional<SiteInstance> dormant = live.stream()
                .filter(instance -> instance.getState() == SiteInstance.State.DORMANT)
                .filter(instance -> policy.getAdmission().admits(key, instance.getOccupants(), party))
                .findFirst();

        // Reserved before the world opens, so a party asking meanwhile counts them
        if (dormant.isPresent()) {
            reserve(dormant.get(), party);
            return releaseOnFailure(dormant.get(), party, opening.wake(site, dormant.get()));
        }

        if (policy.getMax() <= 0 || live.size() < policy.getMax()) {
            return opening.provision(site, key, party);
        }

        final String fallback = policy.getFallbackSiteId();
        if (fallback == null) {
            return CompletableFuture.failedFuture(new IllegalStateException(
                    "Site " + key + " is full and has no fallback"));
        }

        log.info("Site {} is full, sending party of {} to '{}'", key, party.size(), fallback).submit();
        return locate(SiteKey.of(fallback), party, visited);
    }

    private boolean hasRoom(@NotNull SiteInstance instance, @NotNull SitePolicy policy, @NotNull Party party) {
        if (policy.getCapacity() <= 0) {
            return true;
        }

        final Set<UUID> arriving = new HashSet<>(party.getMembers());
        arriving.removeAll(instance.getOccupants());
        return instance.getOccupants().size() + arriving.size() <= policy.getCapacity();
    }

    /**
     * Lets go of a party reserved on an instance whose world then failed to open. Left reserved, they would keep it
     * from ever retiring, and a drain would send them into a world that is not there.
     */
    private @NotNull CompletableFuture<SiteInstance> releaseOnFailure(@NotNull SiteInstance instance, @NotNull Party party,
                                                                      @NotNull CompletableFuture<SiteInstance> open) {
        return open.whenComplete((unused, ex) -> {
            if (ex != null) {
                abandon(instance, party);
            }
        });
    }

    private @NotNull SiteInstance reserve(@NotNull SiteInstance instance, @NotNull Party party) {
        party.getMembers().forEach(instance::addOccupant);
        return instance;
    }
}
