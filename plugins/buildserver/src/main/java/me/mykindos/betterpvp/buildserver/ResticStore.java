package me.mykindos.betterpvp.buildserver;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.jetbrains.annotations.Nullable;

/**
 * Keeps the versions of an entry as restic snapshots tagged with its name. restic reads the repository, its password
 * and the AWS login from the environment.
 */
class ResticStore implements BuildStore {

    private static final String HOST = "builds";
    /** What restic exits with when there is no repository yet. */
    private static final int NO_REPOSITORY = 10;
    /** restic keeps trying for long when the network fails, and the calls behind it wait. */
    private static final Duration LONGEST_CALL = Duration.ofMinutes(5);

    private static final Duration LONGEST_END = Duration.ofSeconds(10);
    /** Keeps one trim short. The rest is left for the next one. */
    private static final String MOST_REPACKED = "200M";

    private final String restic;
    private final Executor queue = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("build-store").factory());
    private final Executor large = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("build-store-large").factory());
    /** The newest one. */
    private volatile Trim trim = new Trim();

    ResticStore(String restic) {
        this.restic = restic;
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
            restic(null, "restore", "latest", "--no-lock", "--host", HOST, "--tag", entry, "--target", folder.toString());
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
        return run(() -> {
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
        restic(folder, "backup", ".", "--retry-lock", "1m", "--host", HOST, "--tag", entry);
    }

    /** The next trim frees the space. restic can't do it during a save, so it waits in line with the large ones. */
    @Override
    public CompletableFuture<Void> delete(String entry) {
        cancelTrim();
        return run(() -> {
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
        for (JsonElement snapshot : snapshots()) {
            if (snapshot.getAsJsonObject().getAsJsonArray("tags").contains(new JsonPrimitive(entry))) {
                command.add(snapshot.getAsJsonObject().get("id").getAsString());
            }
        }
        // Without an id restic goes by its own rules
        if (command.size() > 3) {
            restic(null, command.toArray(String[]::new));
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
                restic(trim::started, null, "forget", "--host", HOST, "--group-by", "host,tags",
                        "--keep-within", "2d", "--keep-within-daily", "30d", "--keep-monthly", "unlimited");
                // Not part of forget, which skips it when there is nothing new to forget and an earlier trim was cut short
                restic(trim::started, null, "prune", "--max-repack-size", MOST_REPACKED);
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
        restic(null, "unlock");
    }

    private Set<String> list() throws IOException, InterruptedException {
        final Set<String> entries = new HashSet<>();
        for (JsonElement snapshot : snapshots()) {
            snapshot.getAsJsonObject().getAsJsonArray("tags").forEach(tag -> entries.add(tag.getAsString()));
        }
        return entries;
    }

    private JsonArray snapshots() throws IOException, InterruptedException {
        return JsonParser.parseString(restic(null, "snapshots", "--no-lock", "--host", HOST)).getAsJsonArray();
    }

    private String restic(@Nullable Path folder, String... arguments) throws IOException, InterruptedException {
        return restic(process -> { }, folder, arguments);
    }

    private String restic(Consumer<Process> started, @Nullable Path folder, String... arguments) throws IOException, InterruptedException {
        final List<String> command = new ArrayList<>(List.of(restic, "--json"));
        command.addAll(List.of(arguments));
        final Path output = Files.createTempFile("restic", ".json");
        final Path errors = Files.createTempFile("restic", ".log");
        try {
            final Process process = new ProcessBuilder(command)
                    .directory(folder == null ? null : folder.toFile())
                    .redirectOutput(output.toFile())
                    .redirectError(errors.toFile())
                    .start();
            started.accept(process);
            process.getOutputStream().close();
            if (!process.waitFor(LONGEST_CALL.toSeconds(), TimeUnit.SECONDS)) {
                // The next call would run into its lock
                process.destroy();
                if (!process.waitFor(LONGEST_END.toSeconds(), TimeUnit.SECONDS)) {
                    process.destroyForcibly().waitFor();
                }
                throw new IOException("restic " + arguments[0] + " took longer than " + LONGEST_CALL);
            }
            final int exit = process.exitValue();
            if (exit == NO_REPOSITORY && !arguments[0].equals("init")) {
                restic(null, "init");
                return restic(folder, arguments);
            }
            if (exit != 0) {
                throw new IOException("restic " + arguments[0] + " exited with " + exit + ": " + Files.readString(errors).strip());
            }
            return Files.readString(output);
        } finally {
            Files.delete(output);
            Files.delete(errors);
        }
    }

    private <T> CompletableFuture<T> run(Callable<T> call) {
        return run(call, queue);
    }

    private static <T> CompletableFuture<T> run(Callable<T> call, Executor queue) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return call.call();
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, queue);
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
                CompletableFuture.delayedExecutor(LONGEST_END.toSeconds(), TimeUnit.SECONDS).execute(process::destroyForcibly);
            }
        }

        synchronized boolean isCancelled() {
            return cancelled;
        }
    }
}
