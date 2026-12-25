package me.mykindos.betterpvp.buildserver;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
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
import org.jetbrains.annotations.Nullable;

/**
 * Keeps every version of an entry as a restic snapshot tagged with its name. restic reads the repository, its password
 * and the AWS login from the environment.
 */
class ResticStore implements BuildStore {

    private static final String HOST = "builds";
    /** What restic exits with when there is no repository yet. */
    private static final int NO_REPOSITORY = 10;
    /** restic keeps trying for long when the network fails, and the calls behind it wait. */
    private static final Duration LONGEST_CALL = Duration.ofMinutes(5);

    private final String restic;
    private final Executor queue = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("build-store").factory());

    ResticStore(String restic) {
        this.restic = restic;
    }

    @Override
    public CompletableFuture<Set<String>> entries() {
        return run(this::list);
    }

    @Override
    public CompletableFuture<Boolean> load(String entry, Path folder) {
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
        return run(() -> {
            // From inside the folder, so the snapshot holds the files at its top level
            restic(folder, "backup", ".", "--host", HOST, "--tag", entry);
            return null;
        });
    }

    private Set<String> list() throws IOException, InterruptedException {
        final Set<String> entries = new HashSet<>();
        for (JsonElement snapshot : JsonParser.parseString(restic(null, "snapshots", "--no-lock", "--host", HOST)).getAsJsonArray()) {
            snapshot.getAsJsonObject().getAsJsonArray("tags").forEach(tag -> entries.add(tag.getAsString()));
        }
        return entries;
    }

    private String restic(@Nullable Path folder, String... arguments) throws IOException, InterruptedException {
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
            process.getOutputStream().close();
            if (!process.waitFor(LONGEST_CALL.toSeconds(), TimeUnit.SECONDS)) {
                process.destroy();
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
        return CompletableFuture.supplyAsync(() -> {
            try {
                return call.call();
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, queue);
    }
}
