package me.mykindos.betterpvp.buildserver;

import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

/**
 * Brings everyone who joins back to where they were last. Others start in the lobby, and everyone respawns there. Builders
 * get creative. Visitors can only look around, as spectators.
 */
@Singleton
class Arrivals implements Listener {

    /** Someone whose build takes longer to load waits for it in the lobby, before the proxy gives up on them. */
    private static final Duration LONGEST_WAIT = Duration.ofSeconds(10);

    private final BuildServerPlugin plugin;
    private final Lobby lobby;
    private final Builds builds;
    private final LastPlaces places;
    private final Executor main;

    @Inject
    Arrivals(BuildServerPlugin plugin, Lobby lobby, Builds builds, LastPlaces places) {
        this.plugin = plugin;
        this.lobby = lobby;
        this.builds = builds;
        this.places = places;
        this.main = plugin.getServer().getScheduler().getMainThreadExecutor(plugin);
    }

    /** Off the main thread, while the player still sees the connection screen. */
    @EventHandler
    public void onSpawnLocation(AsyncPlayerSpawnLocationEvent event) {
        event.setSpawnLocation(lastPlace(event.getConnection().getProfile().getId())
                .completeOnTimeout(Optional.empty(), LONGEST_WAIT.toSeconds(), TimeUnit.SECONDS)
                .join().orElseGet(lobby::getSpawn));
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        event.setRespawnLocation(lobby.getSpawn());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        final Player player = event.getPlayer();
        player.setGameMode(Builders.isBuilder(player) ? GameMode.CREATIVE : GameMode.SPECTATOR);
        if (BuildNames.of(player.getWorld()).isPresent()) {
            // They may have left in the air
            player.setFlying(true);
        } else {
            lastPlace(player.getUniqueId()).thenAccept(found -> found.ifPresent(place -> returnTo(player, place)));
        }
    }

    /** Loads the build they were in. Empty when there is none, or when it can't be loaded. */
    private CompletableFuture<Optional<Location>> lastPlace(UUID player) {
        return places.of(player)
                .thenComposeAsync(place -> place == null
                        ? CompletableFuture.completedFuture(Optional.<Location>empty())
                        : builds.open(place.getBuild()).thenApply(world -> world.map(place::in)), main)
                .exceptionally(error -> {
                    plugin.getSLF4JLogger().error("Could not bring {} back to their build", player, error);
                    return Optional.empty();
                });
    }

    /** Someone who already went to a build of their choice stays there. */
    private void returnTo(Player player, Location place) {
        if (player.isOnline() && BuildNames.of(player.getWorld()).isEmpty()) {
            player.teleportAsync(place).thenAccept(moved -> player.setFlying(true));
        }
    }
}
