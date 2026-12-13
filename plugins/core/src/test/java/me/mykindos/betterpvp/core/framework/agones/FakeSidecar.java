package me.mykindos.betterpvp.core.framework.agones;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * A local HTTP server standing in for the Agones SDK sidecar. Records each call as {@code METHOD /path body}.
 */
final class FakeSidecar implements AutoCloseable {

    private final HttpServer server;
    private final BlockingQueue<String> calls = new LinkedBlockingQueue<>();

    FakeSidecar() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            final String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            calls.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath() + " " + body);
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
    }

    URI base() {
        return URI.create("http://localhost:" + server.getAddress().getPort() + "/");
    }

    /** Every call received so far. A call is recorded before it is answered, so one that completed is here. */
    List<String> take() {
        final List<String> taken = new ArrayList<>();
        calls.drainTo(taken);
        return taken;
    }

    @Override
    public void close() {
        server.stop(0);
    }

}
