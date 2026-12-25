package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Saves builds on a timer, when the last person leaves one, and when the server stops. Trims old versions once nobody is on. */
@Singleton
class Autosave implements Listener, Runnable {

    /** The cluster gives a server three minutes to stop. */
    private static final Duration LONGEST_CLOSE = Duration.ofSeconds(150);

    private final BuildServerPlugin plugin;
    private final Builds builds;
    private final LastPlaces places;
    private final BuildStore store;
    private final UploadLibrary uploads;
    private final Publisher publisher;
    private CompletableFuture<Void> trim = CompletableFuture.completedFuture(null);

    @Inject
    Autosave(BuildServerPlugin plugin, Builds builds, LastPlaces places, BuildStore store, UploadLibrary uploads, Publisher publisher) {
        this.plugin = plugin;
        this.builds = builds;
        this.places = places;
        this.store = store;
        this.uploads = uploads;
        this.publisher = publisher;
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
        if (plugin.getServer().getOnlinePlayers().stream().allMatch(player::equals)) {
            trim = store.trim().exceptionally(error -> {
                plugin.getSLF4JLogger().error("Could not trim the old versions of the builds", error);
                return null;
            });
        }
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
        store.cancelTrim();
        builds.getOpen().forEach(build -> build.getFolder().saveAndWait(deadline));
        places.getSaved().saveAndWait(deadline);
        await(uploads.getSaved(), deadline);
        // Ended with the server, it would leave the store locked
        await(trim, deadline);
        await(publisher.getSending(), deadline);
    }

    private static void await(CompletableFuture<Void> work, Instant deadline) {
        work.copy().completeOnTimeout(null, Math.max(0, Duration.between(Instant.now(), deadline).toMillis()), TimeUnit.MILLISECONDS).join();
    }

    private void saveIfLast(World world, Player leaving) {
        if (world.getPlayers().stream().allMatch(leaving::equals)) {
            builds.getOpen().stream().filter(build -> build.getWorld().equals(world)).forEach(build -> build.getFolder().save());
        }
    }
}
