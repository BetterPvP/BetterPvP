package me.mykindos.betterpvp.buildserver;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;

/**
 * A folder that is kept in the store under one name. It only changes while no save reads it. A save that fails is tried
 * again with the next. Everything here runs on the main thread.
 */
class SavedFolder {

    private final String entry;
    private final Path folder;
    private final Refresh refresh;
    private final BuildStore store;
    private final Executor main;
    private final Logger logger;
    /** Whether the folder holds something the store doesn't. */
    private boolean unsaved;
    private boolean saveAgain;
    private CompletableFuture<Boolean> upload = CompletableFuture.completedFuture(true);

    SavedFolder(String entry, Path folder, Refresh refresh, BuildStore store, Executor main, Logger logger) {
        this.entry = entry;
        this.folder = folder;
        this.refresh = refresh;
        this.store = store;
        this.main = main;
        this.logger = logger;
    }

    /** Saves what changed. While an earlier save still runs, this one follows it. */
    void save() {
        if (!upload.isDone()) {
            saveAgain = true;
            return;
        }
        if (!refresh()) {
            return;
        }
        upload();
        upload.thenAcceptAsync(saved -> {
            unsaved |= !saved;
            if (saveAgain) {
                saveAgain = false;
                save();
            }
        }, main);
    }

    /** Saves a folder the store has no version of yet. */
    void saveAsNew() {
        unsaved = true;
        save();
    }

    /** Saves what changed. Fails when the store doesn't have all of it afterwards. */
    CompletableFuture<Void> saveFully() {
        if (!upload.isDone()) {
            return upload.thenComposeAsync(earlier -> saveFully(), main);
        }
        save();
        final boolean prepared = !unsaved;
        return upload.thenAccept(saved -> {
            if (!prepared || !saved) {
                throw new IllegalStateException("Could not save " + entry);
            }
        });
    }

    /** Saves what changed and waits for it, until the deadline at most. */
    void saveAndWait(Instant deadline) {
        unsaved |= !await(deadline);
        if (upload.isDone() && refresh()) {
            upload();
            await(deadline);
        }
    }

    private void upload() {
        unsaved = false;
        upload = store.save(entry, folder).handle((done, error) -> {
            if (error != null) {
                logger.error("Could not save {}", entry, error);
            }
            return error == null;
        });
    }

    private boolean await(Instant deadline) {
        final long left = Math.max(0, Duration.between(Instant.now(), deadline).toMillis());
        return upload.copy().completeOnTimeout(false, left, TimeUnit.MILLISECONDS).join();
    }

    /** Answers whether there is something to save. One folder that fails must not keep the others from being saved. */
    private boolean refresh() {
        try {
            unsaved |= refresh.refresh();
            return unsaved;
        } catch (IOException | RuntimeException e) {
            logger.error("Could not prepare {} to save it", entry, e);
            unsaved = true;
            return false;
        }
    }

    /** Brings the folder up to date, and answers whether that changed anything. */
    interface Refresh {
        boolean refresh() throws IOException;
    }
}
