package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import lombok.Getter;
import me.mykindos.betterpvp.buildmod.protocol.Uploads;
import net.kyori.adventure.text.Component;

/**
 * What builders uploaded, kept in the store beside the builds. A file is checked before it gets here, away from the main
 * thread and one at a time. Called on the main thread, and the futures complete there.
 */
@Singleton
class UploadLibrary {

    private static final int MOST_UPLOADS = 100;
    /** Inside an upload's folder. WorldEdit goes by what is in the file and not by its name. */
    private static final String SCHEMATIC = "upload.schem";

    private final BuildServerPlugin plugin;
    private final BuildStore store;
    private final Executor main;
    private final Executor checks = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("upload-checks").factory());
    private CompletableFuture<Set<Upload>> uploads;
    /** Done once every file that arrived is in the store or refused. */
    @Getter
    private CompletableFuture<Void> saved = CompletableFuture.completedFuture(null);

    @Inject
    UploadLibrary(BuildServerPlugin plugin, BuildStore store) {
        this.plugin = plugin;
        this.store = store;
        this.main = plugin.getServer().getScheduler().getMainThreadExecutor(plugin);
    }

    /** The newest first. */
    CompletableFuture<List<Upload>> list() {
        return known().thenApplyAsync(known -> known.stream().sorted(Comparator.comparingLong(Upload::getTime).reversed()).toList(), main);
    }

    /** Checks a file and keeps it. Fails with an {@link UploadRefusedException} when it can't be used. The file is gone afterwards. */
    CompletableFuture<Void> add(String name, Path file) {
        final int version = plugin.getServer().getUnsafe().getDataVersion();
        final CompletableFuture<Upload> kept = CompletableFuture.supplyAsync(() -> check(name, file, version), checks)
                .thenCompose(upload -> store.save(upload.entry(), folderOf(upload)).thenApply(done -> upload)
                        .whenComplete((done, error) -> delete(folderOf(upload))))
                .whenComplete((upload, error) -> delete(file));
        saved = CompletableFuture.allOf(saved, kept.handle((upload, error) -> null));
        return kept.thenCombineAsync(known(), (upload, known) -> {
            known.add(upload);
            return null;
        }, main);
    }

    /** The schematic of an upload, or a failure when there is none. Its folder is for the caller to delete. */
    CompletableFuture<Path> fetch(Upload upload) {
        final Path folder = folderOf(upload);
        return store.load(upload.entry(), folder).thenApply(found -> {
            if (!found) {
                throw new IllegalStateException("The store has no " + upload.entry());
            }
            return folder.resolve(SCHEMATIC);
        });
    }

    /** Fails with an {@link UploadRefusedException} when there are too many already. */
    CompletableFuture<Void> requireRoom() {
        return known().thenAcceptAsync(known -> {
            if (known.size() >= MOST_UPLOADS) {
                throw new CompletionException(new UploadRefusedException("full", Component.text(MOST_UPLOADS)));
            }
        }, main);
    }

    private Upload check(String name, Path file, int version) {
        try {
            final Upload upload = new Upload(Uploads.Upload.SCHEMATIC, System.currentTimeMillis(), Files.size(file), Upload.nameOf(name));
            final SchematicFile cleaned = SchematicFile.read(file, version);
            cleaned.write(Files.createDirectories(folderOf(upload)).resolve(SCHEMATIC));
            return upload;
        } catch (IOException e) {
            throw new CompletionException(e);
        }
    }

    private Path folderOf(Upload upload) {
        return plugin.getDataPath().resolve("uploads").resolve(upload.entry());
    }

    /** Read once, since nothing else adds any. Read again when that failed. */
    private CompletableFuture<Set<Upload>> known() {
        if (uploads == null || uploads.isCompletedExceptionally()) {
            uploads = store.entries().thenApply(entries -> entries.stream()
                    .flatMap(entry -> Upload.of(entry).stream())
                    .collect(Collectors.toCollection(HashSet::new)));
        }
        return uploads;
    }

    static void delete(Path path) {
        try {
            Folders.delete(path);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
