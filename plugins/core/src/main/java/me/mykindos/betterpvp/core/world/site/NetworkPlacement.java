package me.mykindos.betterpvp.core.world.site;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.framework.net.Arrival;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import me.mykindos.betterpvp.core.framework.net.RemoteInstance;
import me.mykindos.betterpvp.core.framework.net.SiteDirectory;
import me.mykindos.betterpvp.core.framework.net.SiteHosts;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Placement across a network. Finds a party an instance wherever it lives, and moves players between servers to reach
 * it. Nothing above this changes between one server and twenty.
 * <p>
 * Locating resolves in a fixed order: an instance this server already holds, then one another server holds with room,
 * then a new one on the server {@link SiteHosts} chooses. An owned site goes wherever {@link SiteHosts} says holds it.
 * A site pinned to a server by its policy skips all of that. When no host can be decided, the party stays put.
 */
@Singleton
@CustomLog
public class NetworkPlacement implements Placement, Listener {

    private final Core core;
    private final SiteRegistry registry;
    private final SiteInstances instances;
    private final SiteDirectory directory;
    private final SiteHosts hosts;
    private final PlayerTransfer transfers;
    private final LocalPlacement local;

    @Inject
    NetworkPlacement(@NotNull Core core, @NotNull SiteRegistry registry, @NotNull SiteInstances instances,
                     @NotNull SiteDirectory directory, @NotNull SiteHosts hosts,
                     @NotNull PlayerTransfer transfers, @NotNull LocalPlacement local) {
        this.core = core;
        this.registry = registry;
        this.instances = instances;
        this.directory = directory;
        this.hosts = hosts;
        this.transfers = transfers;
        this.local = local;
    }

    @Override
    public @NotNull String hostFor(@NotNull Site site) {
        final String pinned = site.getPolicy().getServer();
        return pinned == null ? currentServer() : pinned;
    }

    @Override
    public boolean isLocal(@NotNull Site site) {
        return hostFor(site).equals(currentServer());
    }

    @Override
    public @NotNull CompletableFuture<SiteHandle> locate(@NotNull SiteKey key, @NotNull Party party) {
        final Optional<Site> found = registry.get(key.getSiteId());
        if (found.isEmpty()) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("No such site: " + key));
        }

        final Site site = found.get();
        if (site.getPolicy().getServer() != null) {
            return onHost(site, key, party, site.getPolicy().getServer());
        }

        if (key.isOwned()) {
            // An owned site opens on one server at a time, so whichever server holds it is the only answer.
            return hosts.hostFor(key.getSiteId(), key.getOwnerId(), true, currentServer())
                    .thenCompose(host -> onDecidedHost(site, key, party, host));
        }

        return directory.lookup(key.getSiteId(), key.getOwnerId())
                .thenCompose(known -> joinExisting(site, key, party, known))
                .thenCompose(handle -> handle.isPresent()
                        ? CompletableFuture.completedFuture(handle.get())
                        : provisionSomewhere(site, key, party));
    }

    @Override
    public @NotNull CompletableFuture<Boolean> sendAll(@NotNull Collection<Player> travellers,
                                                        @NotNull SiteHandle handle, @Nullable String landing) {
        if (travellers.isEmpty()) {
            return CompletableFuture.completedFuture(false);
        }
        return sendEach(travellers, handle, landing).thenApply(List::isEmpty);
    }

    @Override
    public @NotNull CompletableFuture<List<Player>> sendEach(@NotNull Collection<Player> travellers,
                                                              @NotNull SiteHandle handle, @Nullable String landing) {
        final List<Player> everyone = List.copyOf(travellers);
        if (everyone.isEmpty()) {
            return CompletableFuture.completedFuture(List.of());
        }

        if (handle.getServer().equals(currentServer())) {
            return local.sendAll(everyone, handle, landing)
                    .thenApply(sent -> Boolean.TRUE.equals(sent) ? List.of() : everyone);
        }

        final RemoteInstance destination = new RemoteInstance(handle.getInstanceId(), handle.getKey().getSiteId(),
                handle.getKey().getOwnerId(), handle.getServer(), handle.getWorld(), true, 0);

        return directory.room(handle.getServer()).thenCompose(room -> {
            // A server that has not reported its room is let through, and turns away anyone over its limit itself.
            if (room.isPresent() && !room.get().fits(travellers.size())) {
                travellers.forEach(traveller -> UtilMessage.message(traveller, "core.prefix.server",
                        Translations.component("core.site.server_full").color(NamedTextColor.RED)));
                return CompletableFuture.completedFuture(everyone);
            }

            // Written before the transfer, because the server they land on has no other way to know why they came
            final Arrival arrival = new Arrival(destination, landing, handle.getSeats() > 0);
            final CompletableFuture<?>[] written = travellers.stream()
                    .map(traveller -> directory.expect(traveller.getUniqueId(), arrival))
                    .toArray(CompletableFuture[]::new);
            return CompletableFuture.allOf(written).handle((unused, failure) -> failure)
                    .thenCompose(failure -> {
                        if (failure != null) {
                            log.error("Could not record why {} are travelling to {}, so they stay", travellers.size(),
                                    handle.getServer(), failure).submit();
                            return CompletableFuture.completedFuture(everyone);
                        }
                        return transfers.transferEach(everyone, handle.getServer());
                    });
        });
    }

    /**
     * Puts a player who has just arrived from another server into the instance they were sent for.
     * <p>
     * They land wherever this server would normally have put them, which is why this then moves them. Residency has
     * already run by now and may have placed them somewhere of its own, so this deliberately runs afterwards and
     * wins: being sent here for a site is a stronger claim than where they last logged out.
     */
    @EventHandler
    public void onJoin(@NotNull ClientJoinEvent event) {
        final Player player = event.getPlayer();

        directory.claimArrival(player.getUniqueId()).thenAccept(arrival -> arrival.ifPresent(expected ->
                UtilServer.runTask(core, () -> land(player, expected))));
    }

    private void land(@NotNull Player player, @NotNull Arrival arrival) {
        final RemoteInstance instance = arrival.getInstance();
        final Optional<Site> site = registry.get(instance.getSiteId());
        if (site.isEmpty()) {
            log.warn("{} arrived for site '{}', which this server does not have", player.getName(), instance.getSiteId()).submit();
            return;
        }

        final SiteKey key = instance.getOwnerId() == SiteKey.NO_OWNER
                ? SiteKey.of(instance.getSiteId())
                : SiteKey.of(instance.getSiteId(), instance.getOwnerId());

        instances.locate(key, Party.solo(player.getUniqueId()))
                .thenCompose(located -> local.send(player, handleFor(key, located), arrival.getLanding()))
                // The seat held for this player while they travelled is theirs now, counted as an occupant by the
                // server they are standing on, so holding it in the directory as well would count them twice. A
                // player sent without one gives none back, or it would be another party's.
                .whenComplete((placed, error) -> {
                    if (arrival.isSeated()) {
                        directory.release(instance.getId(), 1);
                    }
                })
                .exceptionally(error -> {
                    log.error("Could not put {} into site {} after they arrived", player.getName(), key, error).submit();
                    return false;
                });
    }

    /** An instance this server holds, or one somewhere else that will take the party. */
    private @NotNull CompletableFuture<Optional<SiteHandle>> joinExisting(@NotNull Site site, @NotNull SiteKey key,
                                                                          @NotNull Party party,
                                                                          @NotNull List<RemoteInstance> known) {
        final List<RemoteInstance> usable = known.stream()
                .filter(RemoteInstance::isReady)
                .filter(instance -> hasRoom(instance, site, party))
                .toList();

        // This server first, so a party that could stay puts nobody through a transfer.
        final Optional<RemoteInstance> here = usable.stream()
                .filter(instance -> instance.isLocal(currentServer()))
                .findFirst();
        if (here.isPresent()) {
            return instances.locate(key, party).thenApply(located -> Optional.of(handleFor(key, located)));
        }

        final Optional<RemoteInstance> elsewhere = usable.stream().findFirst();
        if (elsewhere.isEmpty()) {
            return CompletableFuture.completedFuture(Optional.empty());
        }

        final RemoteInstance chosen = elsewhere.get();
        return directory.reserve(chosen.getId(), party.size(), site.getPolicy().getCapacity())
                .thenApply(reserved -> reserved
                        ? Optional.of(new SiteHandle(chosen.getId(), key, chosen.getServer(), chosen.getWorld(), party.size()))
                        : Optional.empty());
    }

    /** Makes a new instance on whichever server is chosen for it, this one included. */
    private @NotNull CompletableFuture<SiteHandle> provisionSomewhere(@NotNull Site site, @NotNull SiteKey key,
                                                                      @NotNull Party party) {
        return hosts.hostFor(key.getSiteId(), key.getOwnerId(), false, currentServer())
                .thenCompose(host -> onDecidedHost(site, key, party, host));
    }

    private @NotNull CompletableFuture<SiteHandle> onDecidedHost(@NotNull Site site, @NotNull SiteKey key,
                                                                 @NotNull Party party, @NotNull Optional<String> host) {
        if (host.isEmpty()) {
            return CompletableFuture.failedFuture(new IllegalStateException(
                    "No server could be chosen to host " + key + " right now"));
        }
        return onHost(site, key, party, host.get());
    }

    /**
     * Locates on one named server. Locally that is the ordinary path. Remotely it is a promise that the server will
     * have an instance by the time the party lands, which it keeps because their arrival makes it locate one.
     */
    private @NotNull CompletableFuture<SiteHandle> onHost(@NotNull Site site, @NotNull SiteKey key,
                                                          @NotNull Party party, @NotNull String host) {
        if (host.equals(currentServer())) {
            return instances.locate(key, party).thenApply(located -> handleFor(key, located));
        }

        return directory.lookup(key.getSiteId(), key.getOwnerId()).thenApply(known -> known.stream()
                .filter(instance -> instance.getServer().equals(host))
                .filter(instance -> hasRoom(instance, site, party))
                .findFirst()
                .map(instance -> new SiteHandle(instance.getId(), key, host, instance.getWorld()))
                // Nothing of this site is up over there yet. The handle names the server anyway, and the party is
                // sent to it: what they need is an instance when they get there, not one before they leave.
                .orElseGet(() -> new SiteHandle(SiteHandle.PENDING, key, host, "")));
    }

    private boolean hasRoom(@NotNull RemoteInstance instance, @NotNull Site site, @NotNull Party party) {
        final int capacity = site.getPolicy().getCapacity();
        return capacity <= 0 || instance.getOccupants() + party.size() <= capacity;
    }

    private @NotNull SiteHandle handleFor(@NotNull SiteKey key, @NotNull SiteInstance instance) {
        return new SiteHandle(instance.getId(), key, currentServer(), instance.getWorldName());
    }

    private @NotNull String currentServer() {
        return Core.getCurrentRealm().getServer().getName();
    }
}
