package me.mykindos.betterpvp.placement;

import io.nats.client.Connection;
import io.nats.client.Message;
import io.nats.client.Nats;
import io.nats.client.api.StorageType;
import me.mykindos.betterpvp.network.protocol.DirectoryKeys;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import me.mykindos.betterpvp.network.protocol.Subjects;
import me.mykindos.betterpvp.service.lease.Buckets;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Placement started from its config the way the pod starts it, asked over NATS the way servers ask it. */
@DisplayName("The Placement service")
class PlacementServiceTest {

    private static final AtomicInteger NETWORKS = new AtomicInteger();
    private static GenericContainer<?> nats;
    private static String url;

    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final String prefix = "service" + NETWORKS.incrementAndGet();

    @TempDir
    Path folder;

    private FakeKubernetes kubernetes;
    private PlacementService service;
    private Connection server;

    @BeforeAll
    static void startNats() {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker is not running");
        nats = new GenericContainer<>(DockerImageName.parse("nats:2.11-alpine"))
                .withCommand("-js")
                .withExposedPorts(4222)
                .waitingFor(Wait.forLogMessage(".*Server is ready.*", 1));
        nats.start();
        url = "nats://" + nats.getHost() + ":" + nats.getMappedPort(4222);
    }

    @AfterAll
    static void stopNats() {
        if (nats != null) {
            nats.stop();
        }
    }

    @BeforeEach
    void setUp() throws Exception {
        kubernetes = new FakeKubernetes();
        kubernetes.addServer("camp-a", "Allocated", 2, 10);
        kubernetes.addServer("camp-b", "Allocated", 5, 10);
        server = Nats.connect(url);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        if (service != null) {
            service.close();
        }
        kubernetes.close();
        server.close();
    }

    @Test
    @DisplayName("places a camp and answers the same server for it after")
    void placesAndHosts() throws Exception {
        start("");

        final Map<String, String> placed = ask(PlacementMessages.PLACE, Map.of(PlacementMessages.SITE, "camp",
                PlacementMessages.OWNER, "1", PlacementMessages.OWNED, "true"));
        assertEquals(PlacementMessages.PLACED, placed.get(PlacementMessages.OUTCOME));
        assertEquals("camp-b", placed.get(PlacementMessages.SERVER), "the fullest server with room");

        advertise(placed.get(PlacementMessages.SERVER));
        final Map<String, String> again = ask(PlacementMessages.PLACE, Map.of(PlacementMessages.SITE, "camp",
                PlacementMessages.OWNER, "1", PlacementMessages.OWNED, "true"));
        assertEquals(PlacementMessages.HOSTED, again.get(PlacementMessages.OUTCOME));
        assertEquals("camp-b", again.get(PlacementMessages.SERVER));
    }

    @Test
    @DisplayName("a release drops the lease, so the camp is placed afresh")
    void releaseDropsTheLease() throws Exception {
        start("");
        ask(PlacementMessages.PLACE, Map.of(PlacementMessages.SITE, "camp", PlacementMessages.OWNER, "2",
                PlacementMessages.OWNED, "true"));

        final Map<String, String> released = ask(PlacementMessages.RELEASE, Map.of(PlacementMessages.SITE, "camp",
                PlacementMessages.OWNER, "2", PlacementMessages.SERVER, "camp-b"));

        assertEquals(PlacementMessages.RELEASED, released.get(PlacementMessages.OUTCOME));
        assertNull(server.keyValue(DirectoryKeys.leases(prefix)).get(DirectoryKeys.site("camp", 2)));
    }

    @Test
    @DisplayName("places players leaving a server on another server of the role")
    void placesOnARole() throws Exception {
        start("");

        final Map<String, String> answer = ask(PlacementMessages.PLACE_ROLE, Map.of(PlacementMessages.ROLE, "camp",
                PlacementMessages.ASKER, "camp-b"));

        assertEquals(PlacementMessages.PLACED, answer.get(PlacementMessages.OUTCOME));
        assertEquals("camp-a", answer.get(PlacementMessages.SERVER));
    }

    @Test
    @DisplayName("answers a server whose players have set out for a site")
    void prepares() throws Exception {
        start("");

        final Map<String, String> answer = ask(PlacementMessages.PREPARE, Map.of(PlacementMessages.SITE, "camp"));

        assertEquals(PlacementMessages.PREPARED, answer.get(PlacementMessages.OUTCOME));
    }

    @Test
    @DisplayName("allocates a named server staff are going to")
    void allocatesANamedServer() throws Exception {
        start("");

        final Map<String, String> answer = ask(PlacementMessages.ALLOCATE, Map.of(PlacementMessages.SERVER, "camp-a"));

        assertEquals(PlacementMessages.ALLOCATED, answer.get(PlacementMessages.OUTCOME));
        assertEquals("camp-a", answer.get(PlacementMessages.SERVER));
    }

    @Test
    @DisplayName("a request that names no site or no player is unavailable")
    void requestsMissingTheirSubject() throws Exception {
        start("");

        final Map<String, String> noSite = ask(PlacementMessages.PLACE, Map.of(PlacementMessages.OWNER, "3"));
        assertEquals(PlacementMessages.UNAVAILABLE, noSite.get(PlacementMessages.OUTCOME));
        assertEquals("no site was named", noSite.get(PlacementMessages.REASON));

        final Map<String, String> noPlayer = ask(PlacementMessages.JOIN, Map.of());
        assertEquals(PlacementMessages.UNAVAILABLE, noPlayer.get(PlacementMessages.OUTCOME));
        assertEquals("no player was named", noPlayer.get(PlacementMessages.REASON));
    }

    @Test
    @DisplayName("a reply or an unreadable request gets no answer, and the next request still does")
    void ignoresWhatIsNotARequest() throws Exception {
        start("");
        final String subject = Subjects.bus(prefix, PlacementMessages.PLACE);

        final NetworkEnvelope reply = new NetworkEnvelope(PlacementMessages.PLACE, "camp-a", "1", true,
                Map.of(PlacementMessages.SITE, "camp"));
        assertNull(server.request(subject, codec.encode(reply), Duration.ofMillis(500)));
        assertNull(server.request(subject, "garbage".getBytes(StandardCharsets.UTF_8), Duration.ofMillis(500)));

        assertEquals(PlacementMessages.PLACED, ask(PlacementMessages.PLACE, Map.of(PlacementMessages.SITE, "spawn"))
                .get(PlacementMessages.OUTCOME));
    }

    @Test
    @DisplayName("a server that reports itself full gets no new camps")
    void loadReportsAreHeard() throws Exception {
        start("");
        final String load = Subjects.bus(prefix, PlacementMessages.LOAD);
        server.publish(load, "not a report".getBytes(StandardCharsets.UTF_8));
        server.publish(load, codec.encode(new NetworkEnvelope(PlacementMessages.LOAD, "camp-b", null, false,
                Map.of(PlacementMessages.HEAP_USED, "95", PlacementMessages.HEAP_MAX, "100",
                        PlacementMessages.MSPT, "10"))));
        server.flush(Duration.ofSeconds(5));

        String placedOn = null;
        for (int attempt = 0; attempt < 50 && !"camp-a".equals(placedOn); attempt++) {
            placedOn = ask(PlacementMessages.PLACE, Map.of(PlacementMessages.SITE, "camp",
                    PlacementMessages.OWNER, String.valueOf(100 + attempt), PlacementMessages.OWNED, "true"))
                    .get(PlacementMessages.SERVER);
        }
        assertEquals("camp-a", placedOn, "camp-b is hard full, so camps go to camp-a");
    }

    @Test
    @DisplayName("closing stops answering and closes its NATS connection")
    void closes() throws Exception {
        start("");

        service.close();

        assertEquals(Connection.Status.CLOSED, service.getConnection().getStatus());
        assertNull(server.request(Subjects.bus(prefix, PlacementMessages.PLACE), codec.encode(request(
                PlacementMessages.PLACE, Map.of(PlacementMessages.SITE, "camp"))), Duration.ofMillis(500)));
        service = null;
    }

    @Test
    @DisplayName("trusts the cluster certificate it is given")
    void trustsTheClusterCertificate() throws Exception {
        final Path ca = folder.resolve("ca.crt");
        try (InputStream bundled = getClass().getResourceAsStream("/test-cluster-ca.crt")) {
            Files.copy(Objects.requireNonNull(bundled), ca);
        }
        start(ca.toString());

        assertEquals(PlacementMessages.PLACED, ask(PlacementMessages.PLACE, Map.of(PlacementMessages.SITE, "spawn"))
                .get(PlacementMessages.OUTCOME));
    }

    @Test
    @DisplayName("refuses to start when the cluster certificate can't be read")
    void brokenCertificate() throws Exception {
        final Path ca = folder.resolve("ca.crt");
        Files.writeString(ca, "not a certificate");

        final IOException error = assertThrows(IOException.class, () -> start(ca.toString()));
        assertTrue(error.getMessage().startsWith("Could not trust the cluster certificate"));
    }

    private void start(String caFile) throws IOException {
        final Path token = folder.resolve("token");
        Files.writeString(token, "secret-token");
        final Path config = folder.resolve("config.toml");
        Files.writeString(config, String.join("\n",
                "nats_url = \"" + url + "\"",
                "prefix = \"" + prefix + "\"",
                // One NATS node here, where the cluster's three replicas cannot be placed
                "replicas = 1",
                "kubernetes_url = \"" + kubernetes.url() + "\"",
                "namespace = \"games\"",
                "token_file = \"" + token.toString().replace("\\", "\\\\") + "\"",
                "ca_file = \"" + (caFile.isEmpty() ? folder.resolve("missing.crt") : Path.of(caFile)).toString()
                        .replace("\\", "\\\\") + "\"",
                "[sites]", "camp = \"camp\"", "spawn = \"camp\"",
                "[fleets.camp]", "fleet = \"camp\"", "counter = \"camp-slots\"", ""));
        service = PlacementService.start(PlacementConfig.load(config));
    }

    /** Asks until the service holds its owner lease and answers, as a server retrying a placement would. */
    private Map<String, String> ask(String topic, Map<String, String> payload) throws Exception {
        final byte[] body = codec.encode(request(topic, payload));
        for (int attempt = 0; attempt < 40; attempt++) {
            final Message reply = server.request(Subjects.bus(prefix, topic), body, Duration.ofMillis(500));
            if (reply != null) {
                return codec.decode(reply.getData()).getPayload();
            }
        }
        throw new AssertionError("Placement never answered " + topic);
    }

    private NetworkEnvelope request(String topic, Map<String, String> payload) {
        return new NetworkEnvelope(topic, "camp-test", UUID.randomUUID().toString(), false, new HashMap<>(payload));
    }

    /** What a camp server writes every heartbeat for a camp it has open, which renews its lease. */
    private void advertise(String host) throws Exception {
        final UUID id = UUID.randomUUID();
        Buckets.open(server, DirectoryKeys.instances(prefix), null, StorageType.Memory, 1)
                .put(DirectoryKeys.instance("camp", 1, id), codec.encodeFields(Map.of("id", id.toString(),
                        "site", "camp", "owner", "1", "server", host, "ready", "true", "occupants", "0")));
    }

}
