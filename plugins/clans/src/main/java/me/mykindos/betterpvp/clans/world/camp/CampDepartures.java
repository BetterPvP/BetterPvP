package me.mykindos.betterpvp.clans.world.camp;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.events.ClanKickMemberEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanMemberRemovedElsewhereEvent;
import me.mykindos.betterpvp.clans.clans.events.MemberLeaveClanEvent;
import me.mykindos.betterpvp.clans.world.spawn.Spawn;
import me.mykindos.betterpvp.core.world.site.Party;
import me.mykindos.betterpvp.core.world.site.Placement;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Sends players out of a camp that stopped being theirs to the main spawn, wherever it is held: a member who leaves
 * or is kicked while standing in it, and everyone inside when the clan disbands.
 */
@CustomLog
@Singleton
public class CampDepartures implements Listener {

    /** How long a camp waits for the players inside it to leave before it closes anyway. */
    private static final long CLEAR_SECONDS = 10;

    private final SiteInstances instances;
    private final Placement placement;
    /** Players a closing camp waits for, completed once they are out of its world. */
    private final Map<UUID, CompletableFuture<Void>> leaving = new ConcurrentHashMap<>();

    @Inject
    CampDepartures(@NotNull SiteInstances instances, @NotNull Placement placement) {
        this.instances = instances;
        this.placement = placement;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLeave(@NotNull MemberLeaveClanEvent event) {
        sendOut(event.getPlayer(), event.getClan());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKick(@NotNull ClanKickMemberEvent event) {
        final Player target = Bukkit.getPlayer(event.getTarget().getUniqueId());
        if (target != null) {
            sendOut(target, event.getClan());
        }
    }

    @EventHandler
    public void onRemovedElsewhere(@NotNull ClanMemberRemovedElsewhereEvent event) {
        sendOut(event.getPlayer(), event.getClan());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangedWorld(@NotNull PlayerChangedWorldEvent event) {
        left(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        left(event.getPlayer());
    }

    /**
     * Sends everyone in {@code instance} to the main spawn, completing once they are out of its world or have taken too
     * long. A transfer to another server is accepted well before the player goes, so being sent is not enough.
     */
    @NotNull CompletableFuture<Void> clear(@NotNull SiteInstance instance) {
        final World world = Bukkit.getWorld(instance.getWorldName());
        if (world == null) {
            return CompletableFuture.completedFuture(null);
        }

        return CompletableFuture.allOf(world.getPlayers().stream()
                        .map(this::sendAway)
                        .toArray(CompletableFuture[]::new))
                .completeOnTimeout(null, CLEAR_SECONDS, TimeUnit.SECONDS);
    }

    private void sendOut(@NotNull Player player, @NotNull Clan clan) {
        instances.byWorld(player.getWorld().getName())
                .filter(instance -> instance.getKey().equals(Camps.keyFor(clan)))
                .ifPresent(instance -> sendToSpawn(player));
    }

    /** Completes once the player has left the world they are in, or at once when they cannot be sent. */
    private @NotNull CompletableFuture<Void> sendAway(@NotNull Player player) {
        final UUID id = player.getUniqueId();
        final CompletableFuture<Void> gone = leaving.computeIfAbsent(id, unused -> new CompletableFuture<>());
        sendToSpawn(player).thenAccept(sent -> {
            if (!Boolean.TRUE.equals(sent)) {
                left(player);
            }
        });
        return gone;
    }

    private void left(@NotNull Player player) {
        final CompletableFuture<Void> gone = leaving.remove(player.getUniqueId());
        if (gone != null) {
            gone.complete(null);
        }
    }

    private @NotNull CompletableFuture<Boolean> sendToSpawn(@NotNull Player player) {
        return placement.locate(SiteKey.of(Spawn.SITE_ID), Party.solo(player.getUniqueId()))
                .thenCompose(handle -> placement.send(player, handle))
                .exceptionally(error -> {
                    log.warn("Could not send {} to spawn from a camp that is no longer theirs", player.getName(), error).submit();
                    return false;
                });
    }
}
