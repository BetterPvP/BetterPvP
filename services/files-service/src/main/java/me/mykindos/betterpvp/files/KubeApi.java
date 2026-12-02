package me.mykindos.betterpvp.files;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;

/** The pods of one namespace, and exec into them, through the Kubernetes API. */
public final class KubeApi implements PodExec {

    private static final int CHUNK = 64 * 1024;

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http;
    private final String apiUrl;
    private final String namespace;
    private final Supplier<String> token;

    /** @param token a bearer token, or a supplier of {@code null} for none, read on every call since it rotates */
    public KubeApi(HttpClient http, String apiUrl, String namespace, Supplier<String> token) {
        this.http = http;
        this.apiUrl = apiUrl.endsWith("/") ? apiUrl.substring(0, apiUrl.length() - 1) : apiUrl;
        this.namespace = namespace;
        this.token = token;
    }

    /** A running pod, with the label staff know its server by when it is a game server. */
    public record Pod(String name, @Nullable String server, String phase, List<String> containers) {
    }

    public List<Pod> pods() throws IOException {
        final Map<String, String> servers = new HashMap<>();
        try {
            for (JsonNode server : get("/apis/agones.dev/v1/namespaces/" + namespace + "/gameservers").path("items")) {
                final String label = server.path("metadata").path("labels").path("agones.dev/sdk-label").asText("");
                if (!label.isEmpty()) {
                    servers.put(server.path("metadata").path("name").asText(), label);
                }
            }
        } catch (IOException ignored) {
            // Without Agones every pod is listed by its name alone.
        }

        final List<Pod> pods = new ArrayList<>();
        for (JsonNode pod : get("/api/v1/namespaces/" + namespace + "/pods").path("items")) {
            final String name = pod.path("metadata").path("name").asText();
            final List<String> containers = new ArrayList<>();
            pod.path("spec").path("containers").forEach(container -> containers.add(container.path("name").asText()));
            pods.add(new Pod(name, servers.get(name), pod.path("status").path("phase").asText(), containers));
        }
        pods.sort(Comparator.comparing(Pod::name));
        return pods;
    }

    @Override
    public void exec(@NotNull String pod, @NotNull String container, @NotNull List<String> command,
                     @Nullable InputStream stdin, @NotNull OutputStream stdout) throws IOException {
        final StringBuilder query = new StringBuilder("?container=").append(encode(container))
                .append("&stdout=true&stderr=true&stdin=").append(stdin != null);
        command.forEach(part -> query.append("&command=").append(encode(part)));
        final URI uri = URI.create(apiUrl.replaceFirst("^http", "ws") + "/api/v1/namespaces/" + namespace + "/pods/"
                + encode(pod) + "/exec" + query);

        final Listener listener = new Listener(new ExecStreams(stdout));
        final WebSocket.Builder builder = http.newWebSocketBuilder().subprotocols("v5.channel.k8s.io");
        final String bearer = token.get();
        if (bearer != null) {
            builder.header("Authorization", "Bearer " + bearer.strip());
        }
        try {
            final WebSocket socket = builder.buildAsync(uri, listener).get();
            if (stdin != null) {
                final byte[] frame = new byte[CHUNK + 1];
                int read;
                while ((read = stdin.read(frame, 1, CHUNK)) >= 0) {
                    socket.sendBinary(ByteBuffer.wrap(frame, 0, read + 1), true).get();
                }
                socket.sendBinary(ByteBuffer.wrap(new byte[]{(byte) ExecStreams.CLOSE, ExecStreams.STDIN}), true).get();
            }
            listener.done.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while running " + command.getFirst(), e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof WebSocketHandshakeException handshake) {
                throw new ExecException("The API refused exec into " + pod + ": HTTP "
                        + handshake.getResponse().statusCode());
            }
            throw e.getCause() instanceof IOException io ? io : new IOException(e.getCause());
        }
    }

    private JsonNode get(String path) throws IOException {
        final HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(apiUrl + path)).GET();
        final String bearer = token.get();
        if (bearer != null) {
            request.header("Authorization", "Bearer " + bearer.strip());
        }
        try {
            final HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IOException("GET " + path + " answered " + response.statusCode());
            }
            return mapper.readTree(response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while reading " + path, e);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    /** Hands each message to its stream. A message can arrive in parts, and only the first starts with its stream. */
    private static final class Listener implements WebSocket.Listener {

        private final ExecStreams streams;
        private final CompletableFuture<Void> done = new CompletableFuture<>();
        private boolean starting = true;
        private int stream;

        private Listener(ExecStreams streams) {
            this.streams = streams;
        }

        @Override
        public CompletionStage<?> onBinary(WebSocket socket, ByteBuffer data, boolean last) {
            try {
                if (starting && data.hasRemaining()) {
                    stream = data.get() & 0xff;
                    starting = false;
                }
                if (!starting) {
                    streams.write(stream, data);
                }
                starting = starting || last;
                socket.request(1);
            } catch (IOException e) {
                done.completeExceptionally(e);
                socket.abort();
            }
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket socket, int statusCode, String reason) {
            try {
                streams.finish();
                done.complete(null);
            } catch (IOException e) {
                done.completeExceptionally(e);
            }
            return null;
        }

        @Override
        public void onError(WebSocket socket, Throwable error) {
            done.completeExceptionally(error);
        }
    }
}
