package me.mykindos.betterpvp.files;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Runs the command on this machine instead of in a pod, the way the API would: no shell, stdin closed at its end. */
final class LocalExec implements PodExec {

    final List<List<String>> commands = new ArrayList<>();

    @Override
    public void exec(@NotNull String pod, @NotNull String container, @NotNull List<String> command,
                     @Nullable InputStream stdin, @NotNull OutputStream stdout) throws IOException {
        commands.add(command);
        final Process process = new ProcessBuilder(command).start();
        final Thread feeder = Thread.ofVirtual().start(() -> {
            try (OutputStream in = process.getOutputStream()) {
                if (stdin != null) {
                    stdin.transferTo(in);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        process.getInputStream().transferTo(stdout);
        final String stderr = new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
        try {
            feeder.join();
            if (process.waitFor() != 0) {
                throw new ExecException(stderr.isBlank() ? "exit " + process.exitValue() : stderr.strip());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }
}
