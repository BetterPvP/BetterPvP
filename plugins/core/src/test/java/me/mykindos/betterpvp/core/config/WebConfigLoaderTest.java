package me.mykindos.betterpvp.core.config;

import com.sun.net.httpserver.HttpServer;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Configs read from the web config server: the local file is read first, and whatever the server answers for
 * {@code <base>/<server name>/<config>.yml} overrides it key by key.
 */
class WebConfigLoaderTest {

    @TempDir
    Path folder;

    private HttpServer http;
    private final Map<String, String> answers = new ConcurrentHashMap<>();
    private final List<String> requested = new CopyOnWriteArrayList<>();
    private Realm realmBefore;
    private File local;

    @BeforeEach
    void setUp() throws IOException {
        realmBefore = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(1, new Server(1, "clans-1"), new Season(1, "test", LocalDate.now())));
        http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        http.createContext("/", exchange -> {
            requested.add(exchange.getRequestURI().getPath());
            final String body = answers.get(exchange.getRequestURI().getPath());
            final byte[] bytes = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(body == null ? 404 : 200, body == null ? -1 : bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        http.start();
        local = folder.resolve("shops.yml").toFile();
        Files.writeString(local.toPath(), """
                tax: 5
                market:
                  open: true
                  hours: 8
                """);
    }

    @AfterEach
    void tearDown() {
        http.stop(0);
        Core.setCurrentRealm(realmBefore);
        Thread.interrupted();
    }

    @Test
    @DisplayName("The server's values override the local file's, nested ones too, and keys only the file has stay")
    void webValuesOverrideLocalOnes() {
        answers.put("/configs/clans-1/shops/shops.yml", """
                tax: 7
                market:
                  hours: 12
                  stalls:
                    max: 3
                """);

        final ExtendedYamlConfiguration config = loader("/configs").loadConfig("shops/shops", local);

        assertEquals(7, config.getInt("tax"));
        assertEquals(12, config.getInt("market.hours"));
        assertTrue(config.getBoolean("market.open"));
        assertEquals(3, config.getInt("market.stalls.max"));
        assertEquals(List.of("/configs/clans-1/shops/shops.yml"), requested);
    }

    @Test
    @DisplayName("A base URL with a trailing slash asks for the same path")
    void aTrailingSlashIsNotDoubled() {
        loader("/configs/").loadConfig("shops", local);

        assertEquals(List.of("/configs/clans-1/shops.yml"), requested);
    }

    @Test
    @DisplayName("A config the server doesn't have is the local file, and the server is still asked next time")
    void aMissingWebConfigKeepsTheServerAvailable() {
        final WebConfigLoader loader = loader("/configs");

        final ExtendedYamlConfiguration config = loader.loadConfig("shops", local);
        loader.loadConfig("shops", local);

        assertEquals(5, config.getInt("tax"));
        assertTrue(loader.isWebConfigAvailable());
        assertEquals(2, requested.size());
    }

    @Test
    @DisplayName("A config that isn't valid YAML is ignored, and the server isn't asked again until reset")
    void invalidYamlStopsAskingUntilReset() {
        answers.put("/configs/clans-1/shops.yml", "tax: [unclosed");
        final WebConfigLoader loader = loader("/configs");

        final ExtendedYamlConfiguration config = loader.loadConfig("shops", local);
        loader.loadConfig("shops", local);

        assertEquals(5, config.getInt("tax"));
        assertFalse(loader.isWebConfigAvailable());
        assertEquals(1, requested.size());

        loader.resetWebConfigStatus();
        loader.loadConfig("shops", local);
        assertTrue(requested.size() == 2 && !loader.isWebConfigAvailable());
    }

    @Test
    @DisplayName("A server nobody answers on leaves the local file, and is tried again next time")
    void anUnreachableServerIsTriedAgain() {
        final int port = http.getAddress().getPort();
        http.stop(0);
        final WebConfigLoader loader = new WebConfigLoader("http://127.0.0.1:" + port + "/configs");

        final ExtendedYamlConfiguration config = loader.loadConfig("shops", local);

        assertEquals(5, config.getInt("tax"));
        assertTrue(loader.isWebConfigAvailable());
    }

    @Test
    @DisplayName("A fetch slower than the timeout leaves the local file, and the calling thread isn't interrupted")
    void aSlowServerTimesOutWithoutInterruptingTheCaller() {
        answers.put("/configs/clans-1/shops.yml", "tax: 7\n");
        // A fetch that never runs is as slow as a fetch can be, so only the timeout can end the wait
        final Executor neverRuns = task -> { };
        final WebConfigLoader loader = new WebConfigLoader(
                "http://127.0.0.1:" + http.getAddress().getPort() + "/configs", Duration.ofMillis(50), neverRuns);

        final ExtendedYamlConfiguration config = loader.loadConfig("shops", local);

        assertEquals(5, config.getInt("tax"));
        assertFalse(Thread.currentThread().isInterrupted());
    }

    private WebConfigLoader loader(String path) {
        return new WebConfigLoader("http://127.0.0.1:" + http.getAddress().getPort() + path);
    }
}
