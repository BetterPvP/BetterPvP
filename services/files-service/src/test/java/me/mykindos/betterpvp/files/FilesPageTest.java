package me.mykindos.betterpvp.files;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FilesPageTest {

    private HttpServer server;
    private final List<KubeApi.Pod> pods = List.of(
            new KubeApi.Pod("spawn-jbbhk-84v85", "spawn-1", "Running", List.of("minecraft-server")));

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        new FilesPage(() -> pods, new PodFiles((pod, container, command, stdin, stdout) -> {
            if (command.getFirst().equals("cat")) {
                if (command.get(1).endsWith("missing")) {
                    throw new PodExec.ExecException("cat: " + command.get(1) + ": No such file or directory");
                }
                stdout.write("polar bytes".getBytes(StandardCharsets.UTF_8));
            } else {
                stdout.write("regular file|11|1700000000|/data/camp.polar\n".getBytes(StandardCharsets.UTF_8));
            }
        }), Set.of("pc.example.ts.net")).register(server);
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    /** A raw request, since Java's HTTP client won't set the Host header. */
    private String get(String path, String host) throws IOException {
        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), server.getAddress().getPort())) {
            final OutputStream out = socket.getOutputStream();
            out.write(("GET " + path + " HTTP/1.1\r\nHost: " + host + "\r\nConnection: close\r\n\r\n")
                    .getBytes(StandardCharsets.US_ASCII));
            out.flush();
            final InputStream in = socket.getInputStream();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void listsPodsWithTheirServerLabel() throws IOException {
        final String page = get("/", "localhost:4477");
        assertTrue(page.startsWith("HTTP/1.1 200"), page);
        assertTrue(page.contains("spawn-1"), page);
        assertTrue(page.contains("/browse?pod=spawn-jbbhk-84v85&amp;c=minecraft-server&amp;path=%2F")
                || page.contains("/browse?pod=spawn-jbbhk-84v85&c=minecraft-server&path=%2F"), page);
    }

    @Test
    void listsAFolderWithDownloadLinks() throws IOException {
        final String page = get("/browse?pod=spawn-1&c=minecraft-server&path=/data", "127.0.0.1:4477");
        assertTrue(page.contains("camp.polar"), page);
        assertTrue(page.contains("/file?pod=spawn-1&c=minecraft-server&path=%2Fdata%2Fcamp.polar"), page);
        assertTrue(page.contains("11 B"), page);
    }

    @Test
    void downloadsAFileAsAnAttachment() throws IOException {
        final String response = get("/file?pod=p&c=c&path=/data/camp.polar", "localhost");
        assertTrue(response.startsWith("HTTP/1.1 200"), response);
        assertTrue(response.toLowerCase().contains("content-disposition: attachment; filename=\"camp.polar\""), response);
        assertTrue(response.endsWith("polar bytes") || response.contains("polar bytes"), response);
    }

    @Test
    void aFailedDownloadIsAnErrorPage() throws IOException {
        final String response = get("/file?pod=p&c=c&path=/data/missing", "localhost");
        assertTrue(response.startsWith("HTTP/1.1 502"), response);
        assertTrue(response.contains("No such file or directory"), response);
    }

    @Test
    void refusesAnyOtherHost() throws IOException {
        // A page on another site that points its name at 127.0.0.1 still sends its own name.
        final String response = get("/", "evil.example:4477");
        assertTrue(response.startsWith("HTTP/1.1 403"), response);
    }

    @Test
    void opensThroughANameItWasGiven() throws IOException {
        assertTrue(get("/", "pc.example.ts.net:4477").startsWith("HTTP/1.1 200"));
        assertTrue(get("/", "pcxexample.ts.net:4477").startsWith("HTTP/1.1 403"));
    }

    @Test
    void showsSizesReadably() {
        assertEquals("512 B", FilesPage.size(512));
        assertEquals("1.5 KB", FilesPage.size(1536));
        assertEquals("3.0 MB", FilesPage.size(3L * 1024 * 1024));
    }
}
