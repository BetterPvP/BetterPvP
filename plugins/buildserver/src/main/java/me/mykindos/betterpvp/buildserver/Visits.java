package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.buildmod.protocol.Visit;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Takes builders to uploaded worlds, where they only look around. The world is a copy that is fetched for the first visitor
 * and dropped after the last one, so the upload stays as it is whatever happens there. Runs on the main thread.
 */
@Singleton
class Visits implements Listener {

    private final BuildServerPlugin plugin;
    private final UploadLibrary library;
    private final Lobby lobby;
    private final Executor main;
    private final Map<Upload, OpenUpload> open = new HashMap<>();
    /** Every load waits in line with the saves, so nobody gets more than one. */
    private final Set<UUID> waiting = new HashSet<>();

    @Inject
    Visits(BuildServerPlugin plugin, UploadLibrary library, Lobby lobby) {
        this.plugin = plugin;
        this.library = library;
        this.lobby = lobby;
        this.main = plugin.getServer().getScheduler().getMainThreadExecutor(plugin);
    }

    void visit(Player player, Upload upload) {
        if (!waiting.add(player.getUniqueId())) {
            return;
        }
        final Component name = Component.text(upload.getName());
        player.sendMessage(Component.translatable("buildserver.build.opening", NamedTextColor.GREEN, name));
        final OpenUpload visited = open.computeIfAbsent(upload, wanted -> new OpenUpload(load(wanted)));
        visited.arriving++;
        visited.spawn.thenComposeAsync(player::teleportAsync, main).whenCompleteAsync((moved, error) -> {
            waiting.remove(player.getUniqueId());
            visited.arriving--;
            if (error != null) {
                plugin.getSLF4JLogger().error("Could not open {}", upload.entry(), error);
                player.sendMessage(Component.translatable("buildserver.build.failed", NamedTextColor.RED, name));
            }
            closeEmpty();
        }, main);
    }

    private CompletableFuture<Location> load(Upload upload) {
        final Path folder = lobby.folderOf(upload.toWorld());
        // Everything that can fail comes before the world
        return library.fetch(upload, folder).thenApply(done -> WorldFile.spawnOf(folder)).thenApplyAsync(spawn -> {
            final World world = VoidWorld.load(plugin.getServer(), upload.toWorld());
            VoidWorld.calm(world);
            world.setAutoSave(false);
            spawn.setWorld(world);
            return spawn;
        }, main);
    }

    @EventHandler
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        final Player player = event.getPlayer();
        final Optional<Upload> visited = uploadOf(player.getWorld());
        if (visited.isPresent()) {
            player.setGameMode(GameMode.SPECTATOR);
        } else if (uploadOf(event.getFrom()).isPresent() && Builders.isBuilder(player)) {
            player.setGameMode(GameMode.CREATIVE);
            // They may be in the air
            player.setFlying(true);
        } else {
            return;
        }
        ModMessages.send(plugin, player, new Visit(visited.map(Upload::entry).orElse(null), visited.map(Upload::getName).orElse(null)));
        closeSoon();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        closeSoon();
    }

    /** The player who leaves is still in the world until the event is over. */
    private void closeSoon() {
        plugin.getServer().getScheduler().runTask(plugin, this::closeEmpty);
    }

    private void closeEmpty() {
        open.entrySet().removeIf(entry -> {
            final OpenUpload upload = entry.getValue();
            if (upload.arriving > 0) {
                return false;
            }
            // One that failed can be tried again
            if (upload.spawn.isCompletedExceptionally()) {
                return true;
            }
            final World world = upload.spawn.join().getWorld();
            if (!world.getPlayers().isEmpty() || !plugin.getServer().unloadWorld(world, false)) {
                return false;
            }
            try {
                Folders.delete(lobby.folderOf(world.getKey()));
            } catch (IOException e) {
                // The next visit clears it
                plugin.getSLF4JLogger().warn("Could not delete the world of {}", entry.getKey().entry(), e);
            }
            return true;
        });
    }

    boolean isOpen(Upload upload) {
        return open.containsKey(upload);
    }

    /** The upload a world is a copy of. */
    Optional<Upload> uploadOf(World world) {
        return open.keySet().stream().filter(upload -> upload.toWorld().equals(world.getKey())).findAny();
    }

    @RequiredArgsConstructor
    private static class OpenUpload {

        /** Where people arrive, once the world is there. */
        private final CompletableFuture<Location> spawn;
        /** Who is on the way, and not in the world yet. */
        private int arriving;
    }
}
