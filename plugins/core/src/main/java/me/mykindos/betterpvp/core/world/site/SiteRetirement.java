package me.mykindos.betterpvp.core.world.site;

import lombok.CustomLog;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Takes instances out of service: putting them to sleep, handing them to another server, and destroying them, plus the
 * sweep that retires instances left empty past their site's grace period.
 */
@CustomLog
final class SiteRetirement {

    private final SiteInstanceIndex index;
    private final SiteRegistry registry;
    private final SiteWorlds worlds;
    private final SiteInstanceStore store;
    private final ServerRole role;

    SiteRetirement(@NotNull SiteInstanceIndex index, @NotNull SiteRegistry registry, @NotNull SiteWorlds worlds,
                   @NotNull SiteInstanceStore store, @NotNull ServerRole role) {
        this.index = index;
        this.registry = registry;
        this.worlds = worlds;
        this.store = store;
        this.role = role;
    }

    /** See {@link SiteInstances#sleep(UUID)}. */
    @NotNull CompletableFuture<Void> sleep(@NotNull UUID id) {
        final SiteInstance instance = index.find(id).orElse(null);
        if (instance == null || instance.getState() != SiteInstance.State.READY) {
            return CompletableFuture.completedFuture(null);
        }

        instance.setState(SiteInstance.State.RELEASING);
        return worlds.unload(instance.getWorldName()).thenRun(() -> {
            instance.setState(SiteInstance.State.DORMANT);
            store.updateState(id, SiteInstance.State.DORMANT);
            UtilServer.callEvent(new SiteInstanceDormantEvent(instance));
            log.info("Site instance {} ({}) is dormant", id, instance.getKey()).submit();
        }).whenComplete(index.restoreOnFailure(instance, SiteInstance.State.READY, "put to sleep"));
    }

    /** See {@link SiteInstances#handOff(UUID)}. */
    @NotNull CompletableFuture<Void> handOff(@NotNull UUID id) {
        final SiteInstance instance = index.find(id).orElse(null);
        if (instance == null) {
            return CompletableFuture.completedFuture(null);
        }

        final SiteInstance.State before = instance.getState();
        instance.setState(SiteInstance.State.RELEASING);
        return worlds.unload(instance.getWorldName()).thenCompose(unused -> {
            final SiteInstanceHandoffEvent event = new SiteInstanceHandoffEvent(instance, !Bukkit.isPrimaryThread());
            UtilServer.callEvent(event);
            // A record that was not written keeps the instance here, closed, so nothing hands it on half saved
            return event.whenSaved().whenComplete((saved, ex) -> {
                if (ex != null) {
                    instance.setState(SiteInstance.State.DORMANT);
                    store.updateState(id, SiteInstance.State.DORMANT);
                }
            });
        }).thenRun(() -> {
            index.remove(id);
            store.delete(id);
            log.info("Handed off site instance {} ({})", id, instance.getKey()).submit();
        }).whenComplete((unused, ex) -> {
            if (instance.getState() != SiteInstance.State.DORMANT) {
                index.restoreOnFailure(instance, before, "hand off").accept(unused, ex);
            } else if (ex != null) {
                log.error("Could not hand off site instance {} ({}), its record was not written, so it stays here dormant",
                        id, instance.getKey(), ex).submit();
            }
        });
    }

    /** See {@link SiteInstances#release(UUID, boolean)}. */
    @NotNull CompletableFuture<Void> release(@NotNull UUID id, boolean force) {
        final SiteInstance instance = index.find(id).orElse(null);
        if (instance == null) {
            return CompletableFuture.completedFuture(null);
        }

        if (!force && !instance.isEmpty()) {
            log.warn("Refusing to release site instance {} - still has {} occupant(s)", id, instance.getOccupants().size()).submit();
            return CompletableFuture.completedFuture(null);
        }

        final SiteInstance.State before = instance.getState();
        instance.setState(SiteInstance.State.RELEASING);
        return worlds.destroy(instance.getWorldName()).thenRun(() -> {
            index.remove(id);
            store.delete(id);
            log.info("Released site instance {} ({})", id, instance.getKey()).submit();
        }).whenComplete(index.restoreOnFailure(instance, before, "release"));
    }

    /**
     * Retires instances that have sat empty past their site's grace period, destroying the ones whose worlds are
     * disposable and unloading the ones worth keeping. Instances a site holds ready are left alone.
     */
    void retireEmpty(long now) {
        for (SiteInstance instance : List.copyOf(index.all())) {
            final Optional<Site> site = registry.get(instance.getKey().getSiteId());
            if (site.isEmpty() || !isRetirable(instance, site.get(), now)) {
                continue;
            }

            if (site.get().getPolicy().reapsWhenEmpty()) {
                release(instance.getId(), false);
            } else {
                sleep(instance.getId());
            }
        }
    }

    private boolean isRetirable(@NotNull SiteInstance instance, @NotNull Site site, long now) {
        if (instance.getState() != SiteInstance.State.READY || !instance.isEmpty()) {
            return false;
        }

        final SitePolicy policy = site.getPolicy();
        if (!policy.reapsWhenEmpty() && policy.getDormancy() == SitePolicy.Dormancy.ALWAYS_LOADED) {
            return false;
        }

        // Never retire an instance the site is meant to be holding ready, or a warm instance would be reaped the
        // moment it was provisioned and replaced by another for the same treatment.
        if (index.forKey(instance.getKey()).size() <= policy.readyOn(role)) {
            return false;
        }

        return now - instance.getLastVacatedAt() >= policy.getDormancyGraceSeconds() * 1000L;
    }
}
