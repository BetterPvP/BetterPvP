package me.mykindos.betterpvp.files;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

/** Runs a command in a container of a pod, as {@code kubectl exec} does. */
public interface PodExec {

    /**
     * Runs {@code command} without a shell, writing what it prints to {@code stdout}, and feeding it {@code stdin}
     * when given, which is closed once read to the end.
     *
     * @throws ExecException when the command fails or exits with anything but 0
     */
    void exec(@NotNull String pod, @NotNull String container, @NotNull List<String> command,
              @Nullable InputStream stdin, @NotNull OutputStream stdout) throws IOException;

    /** A command that could not run or did not exit with 0, with what it printed to stderr, or why it failed. */
    final class ExecException extends IOException {
        public ExecException(String message) {
            super(message);
        }
    }
}
