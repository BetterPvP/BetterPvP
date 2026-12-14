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
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * What happens to a player when they join this server, decided by the arrival the sender recorded for them.
 * <ul>
 *     <li>A direct arrival, written by {@code /server}, leaves them where they land.</li>
 *     <li>An arrival for a site puts them in it. Only an unowned site sent to this server opens here without asking.
 *     Anything else goes wherever {@link Placement} says holds it, so a stale or misdirected arrival moves the player
 *     to the server holding the site's lease rather than opening a second copy here.</li>
 *     <li>No arrival on a camp server of a network means nobody sent them, so they are sent home through Placement:
 *     their camp, or Spawn.</li>
 *     <li>Anywhere else, no arrival leaves them to {@link Residency}.</li>
 * </ul>
 * A player who cannot be put where their arrival says is sent home the same way. The arrival is the one
 * {@link LoginArrivals} claimed while they logged in, and a player it already spawned in their site is left there.
 */
@Singleton
@CustomLog
public class Arrivals implements Listener {

    private final Core core;
    private final SiteRegistry registry;
    private final SiteInstances instances;
    private final SiteDirectory directory;
    private final SiteHosts hosts;
    private final PlayerTransfer transfers;
    private final Placement placement;
    private final Residency residency;
    private final LoginArrivals logins;
    private final ServerRole role;

    @Inject
    Arrivals(@NotNull Core core, @NotNull SiteRegistry registry, @NotNull SiteInstances instances,
             @NotNull SiteDirectory directory, @NotNull SiteHosts hosts, @NotNull PlayerTransfer transfers,
             @NotNull Placement placement, @NotNull Residency residency, @NotNull LoginArrivals logins,
             @NotNull RoleGate roles) {
        this.core = core;
        this.registry = registry;
        this.instances = instances;
        this.directory = directory;
        this.hosts = hosts;
        this.transfers = transfers;
        this.placement = placement;
        this.residency = residency;
        this.logins = logins;
        this.role = roles.getRole();
    }

    @EventHandler
    public void onJoin(@NotNull ClientJoinEvent event) {
        final Player player = event.getPlayer();
        final Optional<LoginArrivals.Login> login = logins.take(player.getUniqueId());
        if (login.isPresent()) {
            if (login.get().isLanded()) {
                // They spawned where the arrival says, so only the seat held on the way is left to give back
                login.get().getArrival().ifPresent(this::releaseSeat);
            } else {
                receive(player, login.get().getArrival());
            }
            return;
        }

        // Nothing claimed it while they logged in, as for anyone online when the server finished loading
        directory.claimArrival(player.getUniqueId())
                .exceptionally(error -> {
                    log.error("Could not read why {} came here", player.getName(), error).submit();
                    return Optional.empty();
                })
                .thenAccept(arrival -> UtilServer.runTask(core, () -> receive(player, arrival)));
    }

    private void receive(@NotNull Player player, @NotNull Optional<Arrival> arrival) {
        if (!player.isOnline()) {
            return;
        }

        if (arrival.isPresent()) {
            if (!arrival.get().isDirect()) {
                land(player, arrival.get(), true);
            }
            return;
        }

        if (role == ServerRole.CAMP && directory.isShared()) {
            log.info("{} joined with no arrival, sending them home", player.getName()).submit();
            sendHome(player, () -> residency.rejoin(player));
            return;
        }

        residency.rejoin(player);
    }

    private void land(@NotNull Player player, @NotNull Arrival arrival, boolean homeOnFailure) {
        final RemoteInstance instance = arrival.getInstance();
        if (registry.get(instance.getSiteId()).isEmpty()) {
            log.warn("{} arrived for site '{}', which this server does not have", player.getName(), instance.getSiteId()).submit();
            if (homeOnFailure) {
                sendHome(player, () -> { });
            }
            return;
        }

        final SiteKey key = keyOf(instance);
        final Party party = Party.solo(player.getUniqueId());
        final String here = currentServer();

        final CompletableFuture<SiteHandle> found = instance.getServer().equals(here) && !key.isOwned()
                ? instances.locate(key, party).thenApply(located ->
                        new SiteHandle(located.getId(), key, here, located.getWorldName()))
                : placement.locate(key, party);

        found.thenCompose(handle -> placement.send(player, handle, arrival.getLanding()))
                .whenComplete((placed, error) -> releaseSeat(arrival))
                .exceptionally(error -> {
                    log.error("Could not put {} into site {} after they arrived", player.getName(), key, error).submit();
                    return false;
                })
                .thenAccept(placed -> {
                    if (!Boolean.TRUE.equals(placed) && homeOnFailure) {
                        UtilServer.runTask(core, () -> sendHome(player, () -> { }));
                    }
                });
    }

    /**
     * The seat held for this player while they travelled is theirs now, counted as an occupant by the server they are
     * standing on, so holding it in the directory as well would count them twice. A player sent without one gives none
     * back, or it would be another party's.
     */
    private void releaseSeat(@NotNull Arrival arrival) {
        if (arrival.isSeated()) {
            directory.release(arrival.getInstance().getId(), 1);
        }
    }

    static @NotNull SiteKey keyOf(@NotNull RemoteInstance instance) {
        return instance.getOwnerId() == SiteKey.NO_OWNER
                ? SiteKey.of(instance.getSiteId())
                : SiteKey.of(instance.getSiteId(), instance.getOwnerId());
    }

    /**
     * Sends a player where they would land joining the network, which Placement records an arrival for. When that is
     * this server the new arrival is landed here, with no second trip home if it fails.
     */
    private void sendHome(@NotNull Player player, @NotNull Runnable nowhere) {
        final String here = currentServer();
        hosts.homeFor(player.getUniqueId(), here)
                .exceptionally(error -> Optional.empty())
                .thenAccept(home -> {
                    if (home.isEmpty()) {
                        log.error("Placement found no home for {}", player.getName()).submit();
                        UtilServer.runTask(core, nowhere);
                        return;
                    }

                    if (home.get().equals(here)) {
                        directory.claimArrival(player.getUniqueId()).thenAccept(arrival -> UtilServer.runTask(core, () ->
                                arrival.filter(expected -> !expected.isDirect()).ifPresentOrElse(
                                        expected -> land(player, expected, false),
                                        () -> log.warn("Placement sent {} home to this server without an arrival",
                                                player.getName()).submit())));
                        return;
                    }

                    transfers.transfer(player, home.get()).thenAccept(sent -> {
                        if (!Boolean.TRUE.equals(sent)) {
                            log.warn("Could not send {} home to {}", player.getName(), home.get()).submit();
                        }
                    });
                });
    }

    private @NotNull String currentServer() {
        return Core.getCurrentRealm().getServer().getName();
    }
}
