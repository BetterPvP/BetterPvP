package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.time.Duration;
import java.time.Instant;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Saves builds on a timer, when the last person leaves one, and when the server stops. */
@Singleton
class Autosave implements Listener, Runnable {

    /** The cluster gives a server three minutes to stop. */
    private static final Duration LONGEST_CLOSE = Duration.ofSeconds(150);

    private final BuildServerPlugin plugin;
    private final Builds builds;
    private final LastPlaces places;

    @Inject
    Autosave(BuildServerPlugin plugin, Builds builds, LastPlaces places) {
        this.plugin = plugin;
        this.builds = builds;
        this.places = places;
    }

    @Override
    public void run() {
        rememberPlaces();
        places.getSaved().save();
        // Writing a world out holds up the server, so each gets a tick of its own. An empty one was saved when it emptied.
        long delay = 0;
        for (OpenBuild build : builds.getOpen()) {
            if (!build.getWorld().getPlayers().isEmpty()) {
                plugin.getServer().getScheduler().runTaskLater(plugin, build.getFolder()::save, delay++);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        final Player player = event.getPlayer();
        places.remember(player);
        saveIfLast(player.getWorld(), player);
        places.getSaved().save();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        saveIfLast(event.getFrom(), event.getPlayer());
    }

    /** Call this before everyone is kicked. */
    void rememberPlaces() {
        plugin.getServer().getOnlinePlayers().forEach(places::remember);
    }

    /** Waits until everything is saved, but not so long that the cluster ends the server first. */
    void close() {
        final Instant deadline = Instant.now().plus(LONGEST_CLOSE);
        builds.getOpen().forEach(build -> build.getFolder().saveAndWait(deadline));
        places.getSaved().saveAndWait(deadline);
    }

    private void saveIfLast(World world, Player leaving) {
        if (world.getPlayers().stream().allMatch(leaving::equals)) {
            builds.getOpen().stream().filter(build -> build.getWorld().equals(world)).forEach(build -> build.getFolder().save());
        }
    }
}
