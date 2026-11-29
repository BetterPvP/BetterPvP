package me.mykindos.betterpvp.files;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** An upload never replaces a file that is there, even when the API refuses a command. */
class PodFilesUploadTest {

    private static final String TARGET = "/data/camp.polar";

    @Test
    void aFailedCheckForTheFileDoesNotLetTheUploadReplaceIt() {
        final FlakyFiles pod = new FlakyFiles();
        pod.files.put(TARGET, "the world on the pod");
        final PodFiles files = new PodFiles(pod);

        assertThrows(IOException.class, () -> files.upload("p", "c", "/data", "camp.polar",
                new ByteArrayInputStream("an older copy".getBytes(StandardCharsets.UTF_8))));

        assertEquals("the world on the pod", pod.files.get(TARGET));
    }

    @Test
    void aNewFileIsWrittenInFull() throws IOException {
        final FlakyFiles pod = new FlakyFiles();
        final PodFiles files = new PodFiles(pod);

        files.upload("p", "c", "/data", "camp.polar", new ByteArrayInputStream("a new world".getBytes(StandardCharsets.UTF_8)));

        assertEquals("a new world", pod.files.get(TARGET));
        assertEquals(List.of(TARGET), List.copyOf(pod.files.keySet()), "the upload left a file behind");
    }

    /**
     * A pod's files in memory, run through the commands the way coreutils would, except that the API refuses every
     * {@code stat}.
     */
    private static final class FlakyFiles implements PodExec {

        private final Map<String, String> files = new ConcurrentHashMap<>();

        @Override
        public void exec(@NotNull String pod, @NotNull String container, @NotNull List<String> command,
                         @Nullable InputStream stdin, @NotNull OutputStream stdout) throws IOException {
            switch (command.getFirst()) {
                case "stat" -> throw new ExecException("API refused exec");
                case "dd" -> files.put(command.get(1).substring("of=".length()),
                        new String(stdin == null ? new byte[0] : stdin.readAllBytes(), StandardCharsets.UTF_8));
                case "ln" -> {
                    final String from = command.get(command.size() - 2);
                    final String to = command.getLast();
                    if (files.containsKey(to)) {
                        throw new ExecException("ln: failed to create hard link '" + to + "': File exists");
                    }
                    files.put(to, files.get(from));
                }
                case "rm" -> files.remove(command.getLast());
                default -> throw new ExecException("not a command this pod knows: " + command);
            }
        }
    }
}
