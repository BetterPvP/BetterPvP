package me.mykindos.betterpvp.buildserver;

import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

/** Puts everyone who joins or respawns in the lobby. Builders get creative, and visitors can only look around, as spectators. */
@Singleton
class Arrivals implements Listener {

    private final Lobby lobby;

    @Inject
    Arrivals(Lobby lobby) {
        this.lobby = lobby;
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
        player.setGameMode(Builders.isBuilder(player) ? GameMode.CREATIVE : GameMode.SPECTATOR);
    }
}
