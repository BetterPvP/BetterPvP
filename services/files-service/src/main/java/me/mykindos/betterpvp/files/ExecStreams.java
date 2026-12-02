package me.mykindos.betterpvp.files;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jetbrains.annotations.NotNull;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * Sorts the messages of an exec WebSocket ({@code v5.channel.k8s.io}) into their streams. Each message starts with
 * its stream: 1 is stdout, 2 stderr, and 3 the Status the API sends once the command ends.
 */
final class ExecStreams {

    static final int STDIN = 0;
    static final int STDOUT = 1;
    static final int STDERR = 2;
    static final int STATUS = 3;
    static final int CLOSE = 255;
    private static final int STDERR_LIMIT = 4096;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final OutputStream stdout;
    private final ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    private final ByteArrayOutputStream status = new ByteArrayOutputStream();

    ExecStreams(@NotNull OutputStream stdout) {
        this.stdout = stdout;
    }

    void write(int stream, @NotNull ByteBuffer data) throws IOException {
        final byte[] bytes = new byte[data.remaining()];
        data.get(bytes);
        switch (stream) {
            case STDOUT -> stdout.write(bytes);
            case STDERR -> stderr.write(bytes, 0, Math.min(bytes.length, STDERR_LIMIT - stderr.size()));
            case STATUS -> status.write(bytes);
            default -> { }
        }
    }

    /** Ends the streams once the socket closes, failing unless the API said the command succeeded. */
    void finish() throws IOException {
        if (status.size() == 0) {
            throw new PodExec.ExecException(failure("the API closed the exec before the command ended"));
        }
        final JsonNode result = MAPPER.readTree(status.toByteArray());
        if (!"Success".equals(result.path("status").asText())) {
            throw new PodExec.ExecException(failure(result.path("message").asText("the command failed")));
        }
        stdout.flush();
    }

    private String failure(String reason) {
        final String printed = stderr.toString(StandardCharsets.UTF_8).strip();
        return printed.isEmpty() ? reason : printed;
    }
}
