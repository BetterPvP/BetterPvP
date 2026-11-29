package me.mykindos.betterpvp.smoke;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.output.OutputFrame;
import org.testcontainers.containers.output.WaitingConsumer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

/**
 * One Paper server from the server image in the {@code all} role, with a Postgres of its own and no network.
 * It starts once for the whole run and Testcontainers removes it when the JVM exits.
 */
public final class SmokeServer {

    private static final String DB_NAME = "betterpvp";
    private static final String DB_USER = "betterpvp";
    private static final String DB_PASSWORD = "smoke";
    private static final String RCON_PASSWORD = "smoke";

    private static SmokeServer instance;

    private final Network network = Network.newNetwork();
    private final PostgreSQLContainer postgres;
    private final GenericContainer<?> server;
    private final List<String> lines = new CopyOnWriteArrayList<>();
    private final WaitingConsumer waiting = new WaitingConsumer();

    private SmokeServer() {
        final String image = System.getProperty("smoke.image", "ghcr.io/betterpvp/server:local");
        final Path log = Path.of(System.getProperty("smoke.logs", "build/smoke-logs")).resolve("server.log");

        postgres = new PostgreSQLContainer("postgres:17-alpine")
                .withNetwork(network)
                .withNetworkAliases("postgres")
                .withDatabaseName(DB_NAME)
                .withUsername(DB_USER)
                .withPassword(DB_PASSWORD);

        server = new GenericContainer<>(image)
                .withNetwork(network)
                .withExposedPorts(25565, 25575)
                .withEnv("BPVP_ROLE", "all")
                .withEnv("BPVP_SERVER_NAME", "smoke")
                .withEnv("BPVP_DB_HOST", "postgres:5432")
                .withEnv("BPVP_DB_NAME", DB_NAME)
                .withEnv("BPVP_DB_USER", DB_USER)
                .withEnv("BPVP_DB_PASSWORD", DB_PASSWORD)
                .withEnv("JAVA_OPTS", "-Xmx3G -XX:+UseG1GC")
                // Bots join back to back from one address
                .withEnv("BPVP_CONFIG_SET", "bukkit.yml .settings.connection-throttle -1")
                .withCopyToContainer(Transferable.of(serverProperties()), "/config/server.properties")
                .withLogConsumer(logTo(log))
                .withLogConsumer(waiting)
                .waitingFor(Wait.forLogMessage(".*Done \\(.*\\n", 1).withStartupTimeout(Duration.ofMinutes(10)))
                .dependsOn(postgres);
    }

    public static synchronized SmokeServer get() {
        if (instance == null) {
            instance = new SmokeServer();
            instance.server.start();
        }
        return instance;
    }

    // Bots join directly in offline mode, so they need no accounts
    private static String serverProperties() {
        return String.join("\n",
                "online-mode=false",
                "enforce-secure-profile=false",
                "white-list=false",
                "level-type=minecraft\\:flat",
                "generate-structures=false",
                "spawn-protection=0",
                "view-distance=4",
                "simulation-distance=4",
                "max-players=20",
                "allow-flight=true",
                "enable-rcon=true",
                "rcon.port=25575",
                "rcon.password=" + RCON_PASSWORD,
                "");
    }

    private Consumer<OutputFrame> logTo(Path file) {
        try {
            Files.createDirectories(file.getParent());
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return frame -> {
            final String text = frame.getUtf8String();
            lines.add(text);
            try {
                Files.writeString(file, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException ignored) {
                // The in-memory copy still serves the assertions
            }
        };
    }

    public String host() {
        return server.getHost();
    }

    public int port() {
        return server.getMappedPort(25565);
    }

    /** Runs a console command, such as staff setup a flow needs, and returns the console's answer. */
    public String console(String command) throws IOException {
        try (Rcon rcon = new Rcon(server.getHost(), server.getMappedPort(25575), RCON_PASSWORD)) {
            return rcon.command(command);
        }
    }

    public List<String> log() {
        return List.copyOf(lines);
    }

    /** Waits for a log line containing {@code text}, including lines written before the call. */
    public void awaitLog(String text, Duration timeout) throws TimeoutException {
        if (lines.stream().anyMatch(line -> line.contains(text))) {
            return;
        }
        waiting.waitUntil(frame -> frame.getUtf8String().contains(text), (int) timeout.toSeconds(), TimeUnit.SECONDS);
    }

    public Connection database() throws SQLException {
        return DriverManager.getConnection(postgres.getJdbcUrl(), DB_USER, DB_PASSWORD);
    }

    /**
     * Waits until {@code sql} returns a row and gives its first column. Plugins write in the background, so a row
     * can land a moment after the chat message that announced it.
     */
    public String awaitRow(String sql, Duration timeout, Object... params) throws Exception {
        final long deadline = System.nanoTime() + timeout.toNanos();
        while (true) {
            try (Connection connection = database(); PreparedStatement query = connection.prepareStatement(sql)) {
                for (int i = 0; i < params.length; i++) {
                    query.setObject(i + 1, params[i]);
                }
                try (ResultSet result = query.executeQuery()) {
                    if (result.next()) {
                        return result.getString(1);
                    }
                }
            }
            if (System.nanoTime() > deadline) {
                throw new TimeoutException("No row for " + sql);
            }
            Thread.sleep(250);
        }
    }
}
