package me.mykindos.betterpvp.buildserver;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;

/** Runs restic on one repository. */
@RequiredArgsConstructor
class Restic {

    /** What restic exits with when there is no repository yet. */
    private static final int NO_REPOSITORY = 10;
    /** restic keeps trying for long when the network fails, and the calls behind it wait. */
    private static final Duration LONGEST_CALL = Duration.ofMinutes(5);
    static final Duration LONGEST_END = Duration.ofSeconds(10);

    private final String program;
    /** Names the repository and its logins. What it leaves out comes from the server's own environment. */
    private final Map<String, String> environment;

    JsonArray snapshots(String host) throws IOException, InterruptedException {
        return JsonParser.parseString(run(null, "snapshots", "--no-lock", "--host", host)).getAsJsonArray();
    }

    String run(@Nullable Path folder, String... arguments) throws IOException, InterruptedException {
        return run(process -> { }, folder, arguments);
    }

    String run(Consumer<Process> started, @Nullable Path folder, String... arguments) throws IOException, InterruptedException {
        final List<String> command = new ArrayList<>(List.of(program, "--json"));
        command.addAll(List.of(arguments));
        final Path output = Files.createTempFile("restic", ".json");
        final Path errors = Files.createTempFile("restic", ".log");
        try {
            final ProcessBuilder builder = new ProcessBuilder(command)
                    .directory(folder == null ? null : folder.toFile())
                    .redirectOutput(output.toFile())
                    .redirectError(errors.toFile());
            builder.environment().putAll(environment);
            final Process process = builder.start();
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
                run(null, "init");
                return run(folder, arguments);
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

    static <T> CompletableFuture<T> run(Callable<T> call, Executor queue) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return call.call();
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, queue);
    }
}
