package me.mykindos.betterpvp.core.world.site;

import lombok.CustomLog;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Brings instances into service: provisioning new ones and waking dormant ones. Each open in progress is kept, so a
 * party asking for an instance that is still opening waits on the same open.
 */
@CustomLog
final class SiteOpening {

    private final Map<UUID, CompletableFuture<SiteInstance>> opening = new ConcurrentHashMap<>();
    private final SiteInstanceIndex index;
    private final SiteWorlds worlds;
    private final SiteInstanceStore store;
    private final SiteOwners owners;
    private final SiteOpenTimer timer;

    SiteOpening(@NotNull SiteInstanceIndex index, @NotNull SiteWorlds worlds, @NotNull SiteInstanceStore store,
                @NotNull SiteOwners owners, @NotNull SiteOpenTimer timer) {
        this.index = index;
        this.worlds = worlds;
        this.store = store;
        this.owners = owners;
        this.timer = timer;
    }

    /** The open still in progress for an instance, if it is provisioning or waking. */
    @NotNull Optional<CompletableFuture<SiteInstance>> inProgress(@NotNull UUID id) {
        return Optional.ofNullable(opening.get(id));
    }

    /** Opens a dormant instance's world again. */
    @NotNull CompletableFuture<SiteInstance> wake(@NotNull Site site, @NotNull SiteInstance instance) {
        instance.setState(SiteInstance.State.PROVISIONING);
        final CompletableFuture<SiteInstance> woken = open(site, instance.getKey(), instance.getWorldName()).thenApply(world -> {
            instance.setState(SiteInstance.State.READY);
            store.updateState(instance.getId(), SiteInstance.State.READY);
            log.info("Woke site instance {} ({}) at world '{}'", instance.getId(), instance.getKey(), world.getName()).submit();
            return instance;
        }).whenComplete(index.restoreOnFailure(instance, SiteInstance.State.DORMANT, "wake"));
        opening.put(instance.getId(), woken);
        woken.whenComplete((unused, ex) -> opening.remove(instance.getId(), woken));
        return woken;
    }

    /**
     * Creates a new instance and its world. The instance is registered before its world exists so that concurrent
     * callers count it against the site's maximum rather than racing to provision a second one.
     *
     * @param party who the instance is opened for, reserved at once, or null for one kept ready
     */
    @NotNull CompletableFuture<SiteInstance> provision(@NotNull Site site, @NotNull SiteKey key, @Nullable Party party) {
        final UUID id = UUID.randomUUID();
        final String worldName = worlds.worldNameFor(site, key, id);
        final SiteInstance instance = new SiteInstance(id, key, worldName, SiteInstance.State.PROVISIONING);
        index.put(instance);
        if (party != null) {
            party.getMembers().forEach(instance::addOccupant);
        }

        final CompletableFuture<SiteInstance> provisioned = open(site, key, worldName).thenApply(world -> {
            instance.setState(SiteInstance.State.READY);
            store.save(instance);
            log.info("Provisioned site instance {} ({}) at world '{}'", id, key, world.getName()).submit();
            return instance;
        }).exceptionallyCompose(ex -> {
            index.remove(id);
            return CompletableFuture.failedFuture(ex);
        });
        opening.put(id, provisioned);
        provisioned.whenComplete((unused, ex) -> opening.remove(id, provisioned));
        return provisioned;
    }

    /** Opens an instance's world from whatever its owner says it should be built from, once the owner is ready. */
    private @NotNull CompletableFuture<World> open(@NotNull Site site, @NotNull SiteKey key, @NotNull String worldName) {
        final SiteOpenTimer.Open timing = timer.begin(key, worldName);
        return owners.prepare(site, key).thenCompose(unused -> {
            timing.prepared();
            return worlds.open(site.getWorldSource(), worldName, owners.templateFor(site, key).orElse(null));
        }).whenComplete((world, ex) -> timing.finished(ex == null));
    }
}
