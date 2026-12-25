package me.mykindos.betterpvp.buildserver;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.jetbrains.annotations.Nullable;

/**
 * Keeps the versions of an entry as restic snapshots tagged with its name. restic reads the repository, its password
 * and the AWS login from the environment.
 */
class ResticStore implements BuildStore {

    private static final String HOST = "builds";
    /** Keeps one trim short. The rest is left for the next one. */
    private static final String MOST_REPACKED = "200M";

    private final Restic restic;
    private final Executor queue = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("build-store").factory());
    private final Executor large = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("build-store-large").factory());
    /** The newest one. */
    private volatile Trim trim = new Trim();

    ResticStore(String restic) {
        this.restic = new Restic(restic, Map.of());
    }

    @Override
    public CompletableFuture<Set<String>> entries() {
        cancelTrim();
        return run(this::list);
    }

    @Override
    public CompletableFuture<Boolean> load(String entry, Path folder) {
        cancelTrim();
        return run(() -> {
            if (!list().contains(entry)) {
                return false;
            }
            Folders.delete(folder);
            Files.createDirectories(folder);
            restic.run(null, "restore", "latest", "--no-lock", "--host", HOST, "--tag", entry, "--target", folder.toString());
            return true;
        });
    }

    @Override
    public CompletableFuture<Void> save(String entry, Path folder) {
        return save(entry, folder, queue);
    }

    @Override
    public CompletableFuture<Void> saveLarge(String entry, Path folder) {
        return save(entry, folder, large);
    }

    private CompletableFuture<Void> save(String entry, Path folder, Executor queue) {
        cancelTrim();
        return Restic.run(() -> {
            try {
                backup(entry, folder);
            } catch (IOException e) {
                unlock();
                backup(entry, folder);
            }
            return null;
        }, queue);
    }

    private void backup(String entry, Path folder) throws IOException, InterruptedException {
        // From inside the folder, so the snapshot holds the files at its top level
        restic.run(folder, "backup", ".", "--retry-lock", "1m", "--host", HOST, "--tag", entry);
    }

    /** The next trim frees the space. restic can't do it during a save, so it waits in line with the large ones. */
    @Override
    public CompletableFuture<Void> delete(String entry) {
        cancelTrim();
        return Restic.run(() -> {
            try {
                forget(entry);
            } catch (IOException e) {
                unlock();
                forget(entry);
            }
            return null;
        }, large);
    }

    private void forget(String entry) throws IOException, InterruptedException {
        final List<String> command = new ArrayList<>(List.of("forget", "--retry-lock", "1m"));
        for (JsonElement snapshot : restic.snapshots(HOST)) {
            if (snapshot.getAsJsonObject().getAsJsonArray("tags").contains(new JsonPrimitive(entry))) {
                command.add(snapshot.getAsJsonObject().get("id").getAsString());
            }
        }
        // Without an id restic goes by its own rules
        if (command.size() > 3) {
            restic.run(null, command.toArray(String[]::new));
        }
    }

    @Override
    public CompletableFuture<Void> trim() {
        cancelTrim();
        final Trim trim = new Trim();
        this.trim = trim;
        return run(() -> {
            try {
                unlock();
                restic.run(trim::started, null, "forget", "--host", HOST, "--group-by", "host,tags",
                        "--keep-within", "2d", "--keep-within-daily", "30d", "--keep-monthly", "unlimited");
                // Not part of forget, which skips it when there is nothing new to forget and an earlier trim was cut short
                restic.run(trim::started, null, "prune", "--max-repack-size", MOST_REPACKED);
            } catch (IOException e) {
                if (!trim.isCancelled()) {
                    throw e;
                }
            }
            return null;
        });
    }

    @Override
    public void cancelTrim() {
        trim.cancel();
    }

    /** A server that was killed leaves its lock behind. restic drops only the ones nobody has refreshed for 30 minutes. */
    private void unlock() throws IOException, InterruptedException {
        restic.run(null, "unlock");
    }

    private Set<String> list() throws IOException, InterruptedException {
        final Set<String> entries = new HashSet<>();
        for (JsonElement snapshot : restic.snapshots(HOST)) {
            snapshot.getAsJsonObject().getAsJsonArray("tags").forEach(tag -> entries.add(tag.getAsString()));
        }
        return entries;
    }

    private <T> CompletableFuture<T> run(Callable<T> call) {
        return Restic.run(call, queue);
    }

    /** Lets another thread end a trim that waits its turn or runs. */
    private static class Trim {

        private boolean cancelled;
        private @Nullable Process process;

        synchronized void started(Process process) {
            this.process = process;
            if (cancelled) {
                process.destroy();
            }
        }

        synchronized void cancel() {
            cancelled = true;
            if (process != null) {
                // restic gives its lock back before it ends
                process.destroy();
                CompletableFuture.delayedExecutor(Restic.LONGEST_END.toSeconds(), TimeUnit.SECONDS).execute(process::destroyForcibly);
            }
        }

        synchronized boolean isCancelled() {
            return cancelled;
        }
    }
}
