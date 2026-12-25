package me.mykindos.betterpvp.buildserver;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.Nullable;

/** An asset store with a folder for each version. */
class FolderAssets implements AssetStore {

    private final Path root;
    final List<PublishedWorld> versions = new ArrayList<>();
    /** Who published each version. */
    final List<String> authors = new ArrayList<>();
    boolean down;
    boolean downAfterPublish;
    boolean readOnly;

    FolderAssets(Path root) {
        this.root = root;
    }

    /** Publishes an empty world, and answers its folder. */
    Path publish(String world, @Nullable String build) {
        final PublishedWorld version = new PublishedWorld("version-" + versions.size(), world, Instant.EPOCH.plusSeconds(versions.size()), build);
        versions.add(version);
        authors.add(null);
        try {
            return Files.createDirectories(root.resolve(version.getId()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public CompletableFuture<Collection<PublishedWorld>> versions() {
        return down ? CompletableFuture.failedFuture(new IOException("down")) : CompletableFuture.completedFuture(List.copyOf(versions));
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

    @Override
    public boolean isWritable() {
        return !readOnly;
    }

    @Override
    public CompletableFuture<Void> publish(String world, Path folder, String author, String build) {
        if (down) {
            return CompletableFuture.failedFuture(new IOException("down"));
        }
        try {
            Folders.mirror(folder, publish(world, build));
        } catch (IOException e) {
            return CompletableFuture.failedFuture(e);
        }
        authors.set(authors.size() - 1, author);
        down = downAfterPublish;
        return CompletableFuture.completedFuture(null);
    }

    /** The files of the newest version. */
    Path newest() {
        return root.resolve(versions.getLast().getId());
    }
}
