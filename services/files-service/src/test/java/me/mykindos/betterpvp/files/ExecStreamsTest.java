package me.mykindos.betterpvp.files;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ExecStreamsTest {

    private final ByteArrayOutputStream stdout = new ByteArrayOutputStream();
    private final ExecStreams streams = new ExecStreams(stdout);

    private void send(int stream, String text) throws IOException {
        streams.write(stream, ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void passesStdoutThroughAndSucceeds() throws IOException {
        send(ExecStreams.STDOUT, "hello ");
        send(ExecStreams.STDERR, "noise");
        send(ExecStreams.STDOUT, "world");
        send(ExecStreams.STATUS, "{\"metadata\":{},\"status\":\"Success\"}");
        streams.finish();
        assertEquals("hello world", stdout.toString(StandardCharsets.UTF_8));
    }

    @Test
    void aNonZeroExitFailsWithStderr() throws IOException {
        send(ExecStreams.STDERR, "cat: /data/nope: No such file or directory\n");
        send(ExecStreams.STATUS, "{\"status\":\"Failure\",\"message\":\"command terminated with non-zero exit code\","
                + "\"reason\":\"NonZeroExitCode\"}");
        final IOException failure = assertThrows(PodExec.ExecException.class, streams::finish);
        assertEquals("cat: /data/nope: No such file or directory", failure.getMessage());
    }

    @Test
    void aFailureWithoutStderrGivesTheApisReason() throws IOException {
        send(ExecStreams.STATUS, "{\"status\":\"Failure\",\"message\":\"container not found (\\\"web\\\")\"}");
        assertEquals("container not found (\"web\")",
                assertThrows(PodExec.ExecException.class, streams::finish).getMessage());
    }

    @Test
    void aSocketClosedWithoutAStatusFails() {
        assertThrows(PodExec.ExecException.class, streams::finish);
    }
}
