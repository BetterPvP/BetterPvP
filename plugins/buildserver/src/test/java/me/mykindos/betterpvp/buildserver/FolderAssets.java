package me.mykindos.betterpvp.buildserver;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jetbrains.annotations.Nullable;

/** An asset store with a folder for each version. */
class FolderAssets implements AssetStore {

    private final Path root;
    final List<AssetVersion> versions = new ArrayList<>();
    /** Who published each version. */
    final List<String> authors = new ArrayList<>();
    /** The versions that were downloaded. */
    final List<AssetVersion> loaded = new ArrayList<>();
    boolean down;
    boolean downAfterPublish;
    boolean readOnly;

    FolderAssets(Path root) {
        this.root = root;
    }

    /** Publishes an empty world, and answers its folder. */
    Path publish(String world, @Nullable String build) {
        return publish(world, AssetVersion.WORLD, build);
    }

    /** Publishes a version without files, and answers its folder. */
    Path publish(String asset, String type, @Nullable String build) {
        final AssetVersion version = new AssetVersion("version-" + versions.size(), asset, type, Instant.EPOCH.plusSeconds(versions.size()), build);
        versions.add(version);
        authors.add(null);
        try {
            return Files.createDirectories(root.resolve(version.getId()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public CompletableFuture<Collection<AssetVersion>> versions() {
        return down ? CompletableFuture.failedFuture(new IOException("down")) : CompletableFuture.completedFuture(List.copyOf(versions));
    }

    @Override
    public CompletableFuture<Map<String, List<String>>> files(Collection<AssetVersion> versions, String end) {
        return CompletableFuture.completedFuture(versions.stream().collect(Collectors.toMap(AssetVersion::getId, version ->
                Stream.of(root.resolve(version.getId()).toFile().list()).filter(file -> file.endsWith(end)).toList())));
    }

    @Override
    public CompletableFuture<Void> load(AssetVersion version, Path folder) {
        try {
            Folders.mirror(root.resolve(version.getId()), folder);
            loaded.add(version);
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
    public CompletableFuture<Void> publish(String asset, String type, Path folder, String author, String build) {
        if (down) {
            return CompletableFuture.failedFuture(new IOException("down"));
        }
        try {
            Folders.mirror(folder, publish(asset, type, build));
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
