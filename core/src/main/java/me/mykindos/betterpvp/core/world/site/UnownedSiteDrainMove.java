package me.mykindos.betterpvp.core.world.site;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.agones.DrainRoute;
import me.mykindos.betterpvp.core.framework.agones.ServerDrainEvent;
import me.mykindos.betterpvp.core.framework.net.SiteDirectory;
import me.mykindos.betterpvp.core.framework.net.SiteHosts;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * Moves the players in each unowned site, such as Spawn, to the same site on another server when this server drains.
 * {@link SiteHosts} picks the server, so with Placement it is one of the site's role on the current version. Anybody
 * who cannot be placed goes by the {@link DrainRoute} like everyone else. Without a shared directory there is no other
 * server, so nobody is moved.
 */
@BPvPListener
@Singleton
@CustomLog
public class UnownedSiteDrainMove implements Listener {

    private final SiteInstances instances;
    private final SiteDirectory directory;
    private final SiteHosts hosts;
    private final Placement placement;
    private final DrainRoute route;

    @Inject
    public UnownedSiteDrainMove(@NotNull SiteInstances instances, @NotNull SiteDirectory directory,
                                @NotNull SiteHosts hosts, @NotNull Placement placement,
                                @NotNull DrainRoute route) {
        this.instances = instances;
        this.directory = directory;
        this.hosts = hosts;
        this.placement = placement;
        this.route = route;
    }

    @EventHandler
    public void onDrain(@NotNull ServerDrainEvent event) {
        if (!directory.isShared()) {
            return;
        }

        for (SiteInstance instance : List.copyOf(instances.all())) {
            if (instance.getKey().isOwned()) {
                continue;
            }

            final List<Player> inside = instance.getOccupants().stream()
                    .map(Bukkit::getPlayer)
                    .filter(Objects::nonNull)
                    .filter(player -> !event.isClaimed(player))
                    .toList();
            if (inside.isEmpty()) {
                continue;
            }
            inside.forEach(event::claim);
            move(instance.getKey(), inside);
        }
    }

    /** Sends the players to the site on the server chosen for it, or by the {@link DrainRoute} if none other is. */
    @NotNull CompletableFuture<Boolean> move(@NotNull SiteKey key, @NotNull List<Player> inside) {
        final String here = Core.getCurrentRealm().getServer().getName();
        return hosts.hostFor(key.getSiteId(), key.getOwnerId(), false, here)
                .thenCompose(host -> host.isPresent() && !host.get().equals(here)
                        ? placement.sendAll(stillOnline(inside), new SiteHandle(SiteHandle.PENDING, key, host.get(), ""))
                        : CompletableFuture.completedFuture(false))
                .exceptionally(ex -> {
                    log.error("Could not move the players in site {} off this server, sending them on", key, ex)
                            .submit();
                    return false;
                })
                .thenCompose(placed -> Boolean.TRUE.equals(placed)
                        ? CompletableFuture.completedFuture(true)
                        : route.sendOn(stillOnline(inside)).thenApply(unused -> false));
    }

    private static @NotNull List<Player> stillOnline(@NotNull List<Player> players) {
        return players.stream().filter(Player::isOnline).toList();
    }
}
