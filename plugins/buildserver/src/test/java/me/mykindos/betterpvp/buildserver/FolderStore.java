package me.mykindos.betterpvp.buildserver;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Keeps entries in a local folder, which outlives the server like the real store does. */
class FolderStore implements BuildStore {

    private final Path root;
    /** Entries in the order they were saved. */
    final List<String> saves = new ArrayList<>();
    /** How many saves there were at each trim. */
    final List<Integer> trims = new ArrayList<>();
    /** Runs until it is cancelled. */
    private CompletableFuture<Void> trim = new CompletableFuture<>();
    boolean down;
    boolean savesFail;
    /** While set, saves only finish once it does. */
    CompletableFuture<Void> hold = CompletableFuture.completedFuture(null);

    FolderStore(Path root) {
        this.root = root;
    }

    @Override
    public CompletableFuture<Set<String>> entries() {
        if (down) {
            return CompletableFuture.failedFuture(new IOException("down"));
        }
        try (Stream<Path> entries = Files.list(root)) {
            return CompletableFuture.completedFuture(entries.map(entry -> entry.getFileName().toString()).collect(Collectors.toSet()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public CompletableFuture<Boolean> load(String entry, Path folder) {
        return entries().thenApply(entries -> entries.contains(entry) && copy(root.resolve(entry), folder));
    }

    @Override
    public CompletableFuture<Void> delete(String entry) {
        if (down) {
            return CompletableFuture.failedFuture(new IOException("down"));
        }
        UploadLibrary.delete(root.resolve(entry));
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> saveLarge(String entry, Path folder) {
        return save(entry, folder);
    }

    @Override
    public CompletableFuture<Void> save(String entry, Path folder) {
        if (down || savesFail) {
            return CompletableFuture.failedFuture(new IOException("down"));
        }
        saves.add(entry);
        copy(folder, root.resolve(entry));
        return hold.copy();
    }

    @Override
    public CompletableFuture<Void> trim() {
        trims.add(saves.size());
        trim = new CompletableFuture<>();
        return trim;
    }

    @Override
    public void cancelTrim() {
        trim.complete(null);
    }

    private static boolean copy(Path from, Path to) {
        try {
            Folders.mirror(from, to);
            return true;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
