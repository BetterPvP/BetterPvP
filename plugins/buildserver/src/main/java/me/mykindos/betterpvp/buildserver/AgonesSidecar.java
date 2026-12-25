package me.mykindos.betterpvp.buildserver;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Reports to the Agones sidecar over its local HTTP API. The server image sends the health pings. Without a port there
 * is no sidecar, and nothing is sent.
 */
class AgonesSidecar {

    private static final Duration TIMEOUT = Duration.ofSeconds(2);

    private final @Nullable String port;
    private final Logger logger;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    AgonesSidecar(@Nullable String port, Logger logger) {
        this.port = port;
        this.logger = logger;
    }

    /** Placement can hand the server out once Agones knows it is ready. */
    CompletableFuture<Void> ready() {
        return post("ready");
    }

    /** Agones removes the server after this. */
    CompletableFuture<Void> shutdown() {
        return post("shutdown");
    }

    private CompletableFuture<Void> post(String call) {
        if (port == null) {
            return CompletableFuture.completedFuture(null);
        }
        final HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/" + call))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}"))
                .build();
        return http.sendAsync(request, HttpResponse.BodyHandlers.discarding()).handle((response, error) -> {
            if (error != null) {
                logger.error("Agones did not get {}", call, error);
            } else if (response.statusCode() / 100 != 2) {
                logger.error("Agones answered {} to {}", response.statusCode(), call);
            }
            return null;
        });
    }
}
