package me.mykindos.betterpvp.buildserver;

import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

/**
 * Puts everyone who joins or respawns in the lobby. Builders get creative and go on to where they were last. Visitors can
 * only look around, as spectators.
 */
@Singleton
class Arrivals implements Listener {

    private final BuildServerPlugin plugin;
    private final Lobby lobby;
    private final Builds builds;
    private final LastPlaces places;

    @Inject
    Arrivals(BuildServerPlugin plugin, Lobby lobby, Builds builds, LastPlaces places) {
        this.plugin = plugin;
        this.lobby = lobby;
        this.builds = builds;
        this.places = places;
    }

    @EventHandler
    public void onSpawnLocation(AsyncPlayerSpawnLocationEvent event) {
        event.setSpawnLocation(lobby.getSpawn());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        event.setRespawnLocation(lobby.getSpawn());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        final Player player = event.getPlayer();
        if (!Builders.isBuilder(player)) {
            player.setGameMode(GameMode.SPECTATOR);
            return;
        }
        player.setGameMode(GameMode.CREATIVE);
        places.of(player.getUniqueId()).thenAccept(place -> {
            if (place != null) {
                builds.open(place.getBuild())
                        .thenAccept(world -> world.ifPresent(found -> returnTo(player, place.in(found))))
                        .exceptionally(error -> {
                            plugin.getSLF4JLogger().error("Could not reopen the build {}", place.getBuild(), error);
                            return null;
                        });
            }
        });
    }

    /** Flying, since they may have left in the air. Someone who already went to a build of their choice stays there. */
    private void returnTo(Player player, Location place) {
        if (player.isOnline() && Builds.nameOf(player.getWorld()).isEmpty()) {
            player.teleportAsync(place).thenAccept(moved -> player.setFlying(true));
        }
    }
}
