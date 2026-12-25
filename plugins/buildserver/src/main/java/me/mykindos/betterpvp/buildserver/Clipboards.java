package me.mykindos.betterpvp.buildserver;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardReader;
import com.sk89q.worldedit.session.ClipboardHolder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/** Puts uploaded schematics on the WorldEdit clipboard of a player. */
@Singleton
class Clipboards {

    private final BuildServerPlugin plugin;
    private final UploadLibrary library;
    private final Executor main;

    @Inject
    Clipboards(BuildServerPlugin plugin, UploadLibrary library) {
        this.plugin = plugin;
        this.library = library;
        this.main = plugin.getServer().getScheduler().getMainThreadExecutor(plugin);
    }

    void load(Player player, Upload upload) {
        player.sendMessage(Component.translatable("buildserver.build.opening", NamedTextColor.GREEN, Component.text(upload.getName())));
        library.fetch(upload).thenApply(Clipboards::read).whenCompleteAsync((clipboard, error) -> {
            if (error == null) {
                BukkitAdapter.adapt(player).getSession().setClipboard(new ClipboardHolder(clipboard));
                player.sendMessage(Component.translatable("buildserver.upload.loaded", NamedTextColor.GREEN,
                        Component.text(upload.getName()), Component.text("//paste")));
            } else {
                plugin.getSLF4JLogger().error("Could not load {}", upload.entry(), error);
                player.sendMessage(Component.translatable("buildserver.upload.load-failed", NamedTextColor.RED, Component.text(upload.getName())));
            }
        }, main);
    }

    private static Clipboard read(Path file) {
        final ClipboardFormat format = ClipboardFormats.findByFile(file.toFile());
        if (format == null) {
            throw new IllegalStateException("WorldEdit doesn't know what " + file + " is");
        }
        // This runs on the store's thread, so the next load can't replace the file meanwhile
        try (ClipboardReader reader = format.getReader(Files.newInputStream(file))) {
            return reader.read();
        } catch (IOException e) {
            throw new CompletionException(e);
        } finally {
            UploadLibrary.delete(file.getParent());
        }
    }
}
