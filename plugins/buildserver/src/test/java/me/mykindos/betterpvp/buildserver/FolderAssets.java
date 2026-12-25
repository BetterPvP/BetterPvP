package me.mykindos.betterpvp.buildserver;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.Nullable;

/** An asset store with a folder for each version. */
class FolderAssets implements AssetStore {

    private final Path root;
    private final Map<String, PublishedWorld> newest = new HashMap<>();
    private int versions;
    boolean down;

    FolderAssets(Path root) {
        this.root = root;
    }

    /** Publishes an empty world, and answers its folder. */
    Path publish(String world, @Nullable String build) {
        final PublishedWorld version = new PublishedWorld("version-" + versions++, world, Instant.now(), build);
        newest.put(world, version);
        try {
            return Files.createDirectories(root.resolve(version.getId()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public CompletableFuture<Collection<PublishedWorld>> newest() {
        return down ? CompletableFuture.failedFuture(new IOException("down")) : CompletableFuture.completedFuture(newest.values());
    }

    @Override
    public CompletableFuture<Void> load(PublishedWorld version, Path folder) {
        try {
            Folders.mirror(root.resolve(version.getId()), folder);
            return CompletableFuture.completedFuture(null);
        } catch (IOException e) {
            return CompletableFuture.failedFuture(e);
        }
    }
}
