package me.mykindos.betterpvp.files;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Listing pods over a local HTTP server, and exec over a WebSocket the test plays the API's side of. */
class KubeApiTest {

    private static final String SUCCESS = "{\"status\":\"Success\"}";

    private HttpServer server;
    private final Map<String, String> authorizations = new ConcurrentHashMap<>();

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void podsAreListedByNameWithTheServerAgonesKnowsThemBy() throws Exception {
        final KubeApi api = api(Map.of(
                "/apis/agones.dev/v1/namespaces/bpvp/gameservers", json(200, """
                        {"items":[{"metadata":{"name":"spawn-x1","labels":{"agones.dev/sdk-label":"Spawn-1"}}},
                                  {"metadata":{"name":"camp-y2","labels":{}}}]}"""),
                "/api/v1/namespaces/bpvp/pods", json(200, """
                        {"items":[{"metadata":{"name":"spawn-x1"},"spec":{"containers":[{"name":"minecraft-server"},{"name":"agones-gameserver-sidecar"}]},"status":{"phase":"Running"}},
                                  {"metadata":{"name":"camp-y2"},"spec":{"containers":[{"name":"minecraft-server"}]},"status":{"phase":"Pending"}}]}""")),
                () -> "  token-1\n");

        final List<KubeApi.Pod> pods = api.pods();

        assertEquals(List.of(
                new KubeApi.Pod("camp-y2", null, "Pending", List.of("minecraft-server")),
                new KubeApi.Pod("spawn-x1", "Spawn-1", "Running", List.of("minecraft-server", "agones-gameserver-sidecar"))),
                pods);
        assertEquals("Bearer token-1", authorizations.get("/api/v1/namespaces/bpvp/pods"));
    }

    @Test
    void withoutAgonesEveryPodIsListedByItsNameAlone() throws Exception {
        final KubeApi api = api(Map.of(
                "/apis/agones.dev/v1/namespaces/bpvp/gameservers", json(404, "{}"),
                "/api/v1/namespaces/bpvp/pods", json(200, """
                        {"items":[{"metadata":{"name":"proxy-0"},"spec":{"containers":[]},"status":{"phase":"Running"}}]}""")),
                () -> null);

        assertEquals(List.of(new KubeApi.Pod("proxy-0", null, "Running", List.of())), api.pods());
        assertFalse(authorizations.containsKey("/api/v1/namespaces/bpvp/pods"), "no token means no header");
    }

    @Test
    void aPodListTheApiRefusesFails() throws Exception {
        final KubeApi api = api(Map.of("/api/v1/namespaces/bpvp/pods", json(403, "{}")), () -> null);

        final IOException failure = assertThrows(IOException.class, api::pods);
        assertEquals("GET /api/v1/namespaces/bpvp/pods answered 403", failure.getMessage());
    }

    /** The forward asks for the pods page every half a minute for as long as the service runs. */
    @Test
    void hundredsOfPageLoadsLeaveNothingInMemory() throws Exception {
        final String pod = """
                {"metadata":{"name":"spawn-%d","annotations":{"notes":"%s"}},"spec":{"containers":[{"name":"minecraft-server"}]},"status":{"phase":"Running"}}""";
        final String items = IntStream.range(0, 40).mapToObj(i -> pod.formatted(i, "x".repeat(10_000)))
                .collect(Collectors.joining(","));
        final KubeApi api = api(Map.of("/api/v1/namespaces/bpvp/pods", json(200, "{\"items\":[" + items + "]}")),
                () -> null);
        final HttpServer page = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        new FilesPage(api::pods, new PodFiles(api), Set.of()).register(page);
        page.start();
        try {
            load(page, 20);
            final long before = usedAfterCleanUp();
            load(page, 400);
            final long grown = usedAfterCleanUp() - before;

            // One list is 400 KB, so keeping even a twentieth of each would add 8 MB
            assertTrue(grown < 4_000_000, "the heap grew by " + grown + " bytes");
        } finally {
            page.stop(0);
        }
    }

    private static void load(HttpServer page, int times) throws Exception {
        final HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + page.getAddress().getPort() + "/")).build();
        final HttpClient browser = HttpClient.newHttpClient();
        for (int i = 0; i < times; i++) {
            final HttpResponse<String> answer = browser.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, answer.statusCode());
            assertTrue(answer.body().contains("spawn-39"));
        }
    }

    private static long usedAfterCleanUp() {
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    @Test
    void execAsksForTheCommandOverTheV5ChannelProtocolAndSortsWhatComesBack() throws Exception {
        final Exec exec = new Exec(listener -> {
            // A stdout message in two parts: only the first carries its stream
            listener.onBinary(exec().socket, frame(ExecStreams.STDOUT, "hello "), false);
            listener.onBinary(exec().socket, ByteBuffer.wrap("world".getBytes(StandardCharsets.UTF_8)), true);
            listener.onBinary(exec().socket, frame(ExecStreams.STDERR, "noise"), true);
            listener.onBinary(exec().socket, frame(ExecStreams.STATUS, SUCCESS), true);
            listener.onClose(exec().socket, 1000, "");
        });
        final ByteArrayOutputStream stdout = new ByteArrayOutputStream();

        exec.api("http://kube.local:6443/", () -> "token-2").exec("spawn-x1", "minecraft-server",
                List.of("ls", "-la", "/data/plugins dir"), null, stdout);

        assertEquals("hello world", stdout.toString(StandardCharsets.UTF_8));
        assertEquals(URI.create("ws://kube.local:6443/api/v1/namespaces/bpvp/pods/spawn-x1/exec?container=minecraft-server"
                + "&stdout=true&stderr=true&stdin=false&command=ls&command=-la&command=%2Fdata%2Fplugins+dir"), exec.uri);
        verify(exec.builder).subprotocols("v5.channel.k8s.io");
        verify(exec.builder).header("Authorization", "Bearer token-2");
        verify(exec.socket, never()).sendBinary(any(), anyBoolean());
    }

    @Test
    void stdinIsSentOnItsStreamAndThenClosed() throws Exception {
        final Exec exec = new Exec(listener -> {
            listener.onBinary(exec().socket, frame(ExecStreams.STATUS, SUCCESS), true);
            listener.onClose(exec().socket, 1000, "");
        });

        exec.api("https://kube.local", () -> null).exec("spawn-x1", "minecraft-server", List.of("tee", "/data/a"),
                new ByteArrayInputStream("upload".getBytes(StandardCharsets.UTF_8)), new ByteArrayOutputStream());

        assertTrue(exec.uri.toString().startsWith("wss://kube.local/"));
        assertTrue(exec.uri.toString().contains("&stdin=true"));
        verify(exec.builder, never()).header(anyString(), anyString());
        assertEquals(2, exec.sent.size());
        assertArrayEquals(bytes(ExecStreams.STDIN, "upload"), exec.sent.get(0));
        assertArrayEquals(new byte[]{(byte) ExecStreams.CLOSE, ExecStreams.STDIN}, exec.sent.get(1));
    }

    @Test
    void aSocketClosedBeforeTheCommandEndedFails() {
        final Exec exec = new Exec(listener -> listener.onClose(exec().socket, 1006, ""));

        assertThrows(PodExec.ExecException.class, () -> exec.api("http://kube.local", () -> null)
                .exec("spawn-x1", "minecraft-server", List.of("ls"), null, new ByteArrayOutputStream()));
    }

    @Test
    void anOutputThatCannotBeWrittenAbortsTheSocket() {
        final Exec exec = new Exec(listener -> listener.onBinary(exec().socket, frame(ExecStreams.STDOUT, "x"), true));
        final OutputStream broken = new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                throw new IOException("disk full");
            }
        };

        final IOException failure = assertThrows(IOException.class, () -> exec.api("http://kube.local", () -> null)
                .exec("spawn-x1", "minecraft-server", List.of("cat", "/data/a"), null, broken));
        assertEquals("disk full", failure.getMessage());
        verify(exec.socket).abort();
    }

    @Test
    void aSocketErrorIsTheExecsFailure() {
        final IOException reset = new IOException("connection reset");
        final Exec ioError = new Exec(listener -> listener.onError(exec().socket, reset));
        final Exec otherError = new Exec(listener -> listener.onError(exec().socket, new IllegalStateException("bug")));

        assertSame(reset, assertThrows(IOException.class, () -> ioError.api("http://kube.local", () -> null)
                .exec("spawn-x1", "minecraft-server", List.of("ls"), null, new ByteArrayOutputStream())));
        final IOException wrapped = assertThrows(IOException.class, () -> otherError.api("http://kube.local", () -> null)
                .exec("spawn-x1", "minecraft-server", List.of("ls"), null, new ByteArrayOutputStream()));
        assertTrue(wrapped.getCause() instanceof IllegalStateException);
    }

    @Test
    void anExecTheApiRefusesSaysWhichPodAndWhy() {
        final HttpResponse<?> forbidden = mock(HttpResponse.class);
        when(forbidden.statusCode()).thenReturn(403);
        final Exec exec = new Exec(null);
        exec.connected = CompletableFuture.failedFuture(new WebSocketHandshakeException(forbidden));

        final IOException failure = assertThrows(PodExec.ExecException.class, () -> exec.api("http://kube.local", () -> null)
                .exec("spawn-x1", "minecraft-server", List.of("ls"), null, new ByteArrayOutputStream()));
        assertEquals("The API refused exec into spawn-x1: HTTP 403", failure.getMessage());
    }

    @Test
    void anInterruptedExecFailsAndKeepsTheInterrupt() {
        final Exec exec = new Exec(null);
        exec.connected = new CompletableFuture<>();

        Thread.currentThread().interrupt();
        try {
            final IOException failure = assertThrows(IOException.class, () -> exec.api("http://kube.local", () -> null)
                    .exec("spawn-x1", "minecraft-server", List.of("sleep", "60"), null, new ByteArrayOutputStream()));
            assertEquals("Interrupted while running sleep", failure.getMessage());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    private Exec current;

    private Exec exec() {
        return current;
    }

    /** The API's side of one exec: it records what was asked and plays {@code script} to the listener once connected. */
    private final class Exec {

        final HttpClient http = mock(HttpClient.class);
        final WebSocket.Builder builder = mock(WebSocket.Builder.class);
        final WebSocket socket = mock(WebSocket.class);
        final List<byte[]> sent = new ArrayList<>();
        URI uri;
        CompletableFuture<WebSocket> connected;

        Exec(Consumer<WebSocket.Listener> script) {
            current = this;
            when(http.newWebSocketBuilder()).thenReturn(builder);
            when(builder.subprotocols(anyString())).thenReturn(builder);
            when(builder.header(anyString(), anyString())).thenReturn(builder);
            final ArgumentCaptor<URI> uris = ArgumentCaptor.forClass(URI.class);
            final ArgumentCaptor<WebSocket.Listener> listeners = ArgumentCaptor.forClass(WebSocket.Listener.class);
            when(builder.buildAsync(uris.capture(), listeners.capture())).thenAnswer(call -> {
                uri = uris.getValue();
                if (connected != null) {
                    return connected;
                }
                script.accept(listeners.getValue());
                return CompletableFuture.completedFuture(socket);
            });
            when(socket.sendBinary(any(), anyBoolean())).thenAnswer(call -> {
                final ByteBuffer data = call.getArgument(0);
                final byte[] copy = new byte[data.remaining()];
                data.get(copy);
                sent.add(copy);
                return CompletableFuture.completedFuture(socket);
            });
        }

        KubeApi api(String url, Supplier<String> token) {
            current = this;
            return new KubeApi(http, url, "bpvp", token);
        }
    }

    private KubeApi api(Map<String, Answer> answers, Supplier<String> token) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            final String path = exchange.getRequestURI().getPath();
            final String authorization = exchange.getRequestHeaders().getFirst("Authorization");
            if (authorization != null) {
                authorizations.put(path, authorization);
            }
            final Answer answer = answers.getOrDefault(path, json(404, "{}"));
            final byte[] body = answer.body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(answer.status, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
        return new KubeApi(HttpClient.newHttpClient(), "http://127.0.0.1:" + server.getAddress().getPort() + "/", "bpvp",
                token);
    }

    private static final class Answer {

        private final int status;
        private final String body;

        private Answer(int status, String body) {
            this.status = status;
            this.body = body;
        }
    }

    private static Answer json(int status, String body) {
        return new Answer(status, body);
    }

    private static ByteBuffer frame(int stream, String text) {
        return ByteBuffer.wrap(bytes(stream, text));
    }

    private static byte[] bytes(int stream, String text) {
        final byte[] payload = text.getBytes(StandardCharsets.UTF_8);
        final byte[] frame = Arrays.copyOf(new byte[]{(byte) stream}, payload.length + 1);
        System.arraycopy(payload, 0, frame, 1, payload.length);
        return frame;
    }

    @Test
    void aTrailingSlashOnTheApiUrlIsDropped() throws Exception {
        final KubeApi api = api(Map.of("/api/v1/namespaces/bpvp/pods", json(200, "{\"items\":[]}")), () -> null);

        assertEquals(List.of(), api.pods());
        assertNull(authorizations.get("/api/v1/namespaces/bpvp/pods"));
    }
}
