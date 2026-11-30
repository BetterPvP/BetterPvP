package me.mykindos.betterpvp.sessions.service;

import me.mykindos.betterpvp.service.lease.OwnerLease;
import io.nats.client.Connection;
import io.nats.client.Nats;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import me.mykindos.betterpvp.sessions.ProxySessions;
import me.mykindos.betterpvp.sessions.SessionCalls;
import me.mykindos.betterpvp.sessions.SessionProtocol;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** The service answering over a real NATS server. Skipped when Docker is not running. */
class SessionEndpointTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(3);
    // An instance drops requests once its last renewal is two thirds of this old, so a short lease made a
    // stalled CI runner look like an outage. A standby still takes over within a quarter of it.
    private static final Duration OWNER_TTL = Duration.ofSeconds(6);
    private static final AtomicInteger NETWORKS = new AtomicInteger();

    private static GenericContainer<?> nats;
    private static String url;

    private final List<Connection> connections = new ArrayList<>();
    private SessionEndpoint endpoint;
    private String prefix;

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
        prefix = "sessions" + NETWORKS.incrementAndGet();
        final Connection connection = connect();
        endpoint = instance(connection, "first", () -> { });
        endpoint.start();
        connection.flush(TIMEOUT);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        endpoint.close();
        for (Connection connection : connections) {
            connection.close();
        }
    }

    @RepeatedTest(50)
    void aSecondLoginOfTheSameAccountIsRefused() throws Exception {
        final ProxySessions first = new ProxySessions(new SessionCalls(connect(), prefix, "proxy-1"));
        final ProxySessions second = new ProxySessions(new SessionCalls(connect(), prefix, "proxy-2"));
        final UUID player = UUID.randomUUID();

        assertTrue(first.login(player, "Player", TIMEOUT).join());
        assertFalse(second.login(player, "Player", TIMEOUT).join());

        first.logout(player, TIMEOUT).join();
        assertTrue(second.login(player, "Player", TIMEOUT).join());
    }

    @RepeatedTest(50)
    void onlineAnswersWithEachPlayersProxyAndServer() throws Exception {
        final ProxySessions proxy = new ProxySessions(new SessionCalls(connect(), prefix, "proxy-1"));
        final SessionCalls server = new SessionCalls(connect(), prefix, "hub-abc");
        final UUID player = UUID.randomUUID();
        assertTrue(proxy.login(player, "Steve", TIMEOUT).join());
        claim(server, player, 0).join();

        final Map<String, String> answer = server.ask(SessionProtocol.ONLINE, Map.of(), TIMEOUT).join();
        assertEquals(List.of(new PlayerWhereabouts(player, "Steve", "proxy-1", "hub-abc")),
                PlayerWhereabouts.decode(answer.get(SessionProtocol.PLAYERS)));
    }

    @RepeatedTest(50)
    void aClaimWaitsForTheRelease() throws Exception {
        final SessionCalls source = new SessionCalls(connect(), prefix, "Source");
        final SessionCalls target = new SessionCalls(connect(), prefix, "Target");
        final UUID player = UUID.randomUUID();

        final Map<String, String> granted = claim(source, player, 0).join();
        assertEquals(SessionProtocol.GRANTED, granted.get(SessionProtocol.RESULT));

        final CompletableFuture<Map<String, String>> waiting = claim(target, player, 5_000);
        Thread.sleep(300);
        assertFalse(waiting.isDone());

        final Map<String, String> released = source.ask(SessionProtocol.RELEASE, Map.of(
                SessionProtocol.PLAYER, player.toString(),
                SessionProtocol.SERVER, "Source",
                SessionProtocol.EPOCH, granted.get(SessionProtocol.EPOCH)), TIMEOUT).join();
        assertEquals(SessionProtocol.RELEASED, released.get(SessionProtocol.RESULT));
        assertEquals(SessionProtocol.GRANTED, waiting.join().get(SessionProtocol.RESULT));
    }

    @RepeatedTest(50)
    void aClaimThatWaitsTooLongIsToldWhoHoldsThePlayer() throws Exception {
        final SessionCalls source = new SessionCalls(connect(), prefix, "Source");
        final SessionCalls target = new SessionCalls(connect(), prefix, "Target");
        final UUID player = UUID.randomUUID();

        claim(source, player, 0).join();
        final Map<String, String> held = claim(target, player, 200).join();
        assertEquals(SessionProtocol.HELD, held.get(SessionProtocol.RESULT));
        assertEquals("Source", held.get(SessionProtocol.HOLDER));
    }

    @RepeatedTest(50)
    void aSecondInstanceNeverGrantsAPlayerTheFirstHolds() throws Exception {
        // A rollout or a stray replica: a second instance on the same NATS, with a lease book of its own
        final Connection connection = connect();
        try (SessionEndpoint second = instance(connection, "second", () -> { })) {
            second.start();
            connection.flush(TIMEOUT);
            assertTrue(endpoint.isServing());
            assertFalse(second.isServing());

            final SessionCalls source = new SessionCalls(connect(), prefix, "Source");
            final SessionCalls target = new SessionCalls(connect(), prefix, "Target");
            for (int i = 0; i < 20; i++) {
                final UUID player = UUID.randomUUID();
                assertEquals(SessionProtocol.GRANTED, claim(source, player, 0).join().get(SessionProtocol.RESULT));
                assertEquals(SessionProtocol.HELD, claim(target, player, 0).join().get(SessionProtocol.RESULT),
                        "two instances granted the same player");
            }
        }
    }

    @RepeatedTest(50)
    void aStandbyAnswersOnceTheOwnerHandsTheLeaseBackAndWaitsForHolders() throws Exception {
        final Connection connection = connect();
        try (SessionEndpoint second = instance(connection, "second", () -> { })) {
            second.start();
            assertFalse(second.isServing());

            endpoint.close();
            final SessionCalls source = new SessionCalls(connect(), prefix, "Source");
            awaitAnswering(source);
            assertTrue(second.isServing());

            // It never saw the first instance's leases, so it holds back until holders have heartbeated
            final Map<String, String> answer = claim(source, UUID.randomUUID(), 0).join();
            assertEquals(SessionProtocol.HELD, answer.get(SessionProtocol.RESULT));
            assertFalse(answer.containsKey(SessionProtocol.HOLDER));
        }
    }

    @RepeatedTest(50)
    void aStandbyLearnsWhoHoldsAPlayerFromTheHoldersHeartbeat() throws Exception {
        final Connection sourceConnection = connect();
        final SessionCalls source = new SessionCalls(sourceConnection, prefix, "Source");
        final UUID player = UUID.randomUUID();
        final String epoch = claim(source, player, 0).join().get(SessionProtocol.EPOCH);

        final Connection connection = connect();
        try (SessionEndpoint second = instance(connection, "second", () -> { })) {
            second.start();
            endpoint.close();
            // The standby reports serving before it subscribes, so a heartbeat sent then could reach nobody.
            // ONLINE is its last subscription, so once it answers one the heartbeat's subscription is in place.
            awaitAnswering(source);

            source.tell(SessionProtocol.HEARTBEAT, Map.of(SessionProtocol.SERVER, "Source",
                    SessionProtocol.LEASES, SessionProtocol.encodeLeases(Map.of(player, Long.parseLong(epoch)))));
            sourceConnection.flush(TIMEOUT);
            final SessionCalls target = new SessionCalls(connect(), prefix, "Target");
            final Map<String, String> answer = claim(target, player, 300).join();
            assertEquals(SessionProtocol.HELD, answer.get(SessionProtocol.RESULT));
            assertEquals("Source", answer.get(SessionProtocol.HOLDER));
        }
    }

    @RepeatedTest(50)
    void aReleaseFromAServerThatNoLongerHoldsThePlayerIsStale() throws Exception {
        final SessionCalls holder = new SessionCalls(connect(), prefix, "holder");
        final UUID player = UUID.randomUUID();
        final String epoch = claim(holder, player, 0).join().get(SessionProtocol.EPOCH);

        assertEquals(SessionProtocol.STALE, release(new SessionCalls(connect(), prefix, "other"), player, epoch));
        assertEquals(SessionProtocol.STALE, release(holder, player, String.valueOf(Long.parseLong(epoch) - 1)));
        assertEquals(SessionProtocol.RELEASED, release(holder, player, epoch));
    }

    @RepeatedTest(50)
    void aProxyHeartbeatAndAConnectionAreWhatOnlineAnswers() throws Exception {
        final ProxySessions proxy = new ProxySessions(new SessionCalls(connect(), prefix, "proxy-1"));
        final SessionCalls asker = new SessionCalls(connect(), prefix, "hub-abc");
        final UUID player = UUID.randomUUID();

        // The service handles messages on more than one thread, so a connection that overtakes the heartbeat
        // finds the account bound to no proxy and is dropped. The connection is sent once the binding is seen.
        proxy.heartbeat(Map.of(player, "Steve"), Map.of());
        assertEventually(() -> List.of(new PlayerWhereabouts(player, "Steve", "proxy-1", null))
                .equals(online(asker)));
        proxy.connected(player, "camp-2");

        assertEventually(() -> List.of(new PlayerWhereabouts(player, "Steve", "proxy-1", "camp-2"))
                .equals(online(asker)));
    }

    @RepeatedTest(50)
    void whatTheServiceCannotReadLeavesItAnswering() throws Exception {
        final SessionCalls calls = new SessionCalls(connect(), prefix, "camp-1");
        final Connection raw = connect();
        final String claimSubject = prefix + ".bus." + SessionProtocol.CLAIM;

        raw.publish(claimSubject, "not an envelope".getBytes(StandardCharsets.UTF_8));
        calls.tell(SessionProtocol.CLAIM, Map.of(SessionProtocol.SERVER, "camp-1"));
        calls.tell(SessionProtocol.RELEASE, Map.of(SessionProtocol.PLAYER, UUID.randomUUID().toString()));
        raw.publish(claimSubject, new EnvelopeCodec().encode(new NetworkEnvelope("session.unheard-of", "camp-1", null,
                false, Map.of())));
        raw.flush(TIMEOUT);

        assertEquals(SessionProtocol.GRANTED, claim(calls, UUID.randomUUID(), 0).join().get(SessionProtocol.RESULT));
    }

    @RepeatedTest(50)
    void aLogoutToldWithoutWaitingStillFreesTheAccount() throws Exception {
        final SessionCalls firstCalls = new SessionCalls(connect(), prefix, "proxy-1");
        final ProxySessions first = new ProxySessions(firstCalls);
        final ProxySessions second = new ProxySessions(new SessionCalls(connect(), prefix, "proxy-2"));
        final UUID player = UUID.randomUUID();
        assertTrue(first.login(player, "Player", TIMEOUT).join());

        firstCalls.tell(SessionProtocol.LOGOUT, Map.of(SessionProtocol.PLAYER, player.toString(),
                SessionProtocol.PROXY, "proxy-1"));

        assertEventually(() -> second.login(player, "Player", TIMEOUT).join());
    }

    private String release(SessionCalls calls, UUID player, String epoch) {
        return calls.ask(SessionProtocol.RELEASE, Map.of(SessionProtocol.PLAYER, player.toString(),
                SessionProtocol.SERVER, calls.origin(), SessionProtocol.EPOCH, epoch), TIMEOUT).join()
                .get(SessionProtocol.RESULT);
    }

    private List<PlayerWhereabouts> online(SessionCalls calls) {
        return PlayerWhereabouts.decode(calls.ask(SessionProtocol.ONLINE, Map.of(), TIMEOUT).join()
                .get(SessionProtocol.PLAYERS));
    }

    private static void assertEventually(BooleanSupplier condition) throws InterruptedException {
        final long deadline = System.currentTimeMillis() + TIMEOUT.toMillis();
        while (!condition.getAsBoolean()) {
            assertTrue(System.currentTimeMillis() < deadline, "never happened");
            Thread.sleep(50);
        }
    }

    private static void awaitAnswering(SessionCalls calls) throws InterruptedException {
        final long deadline = System.currentTimeMillis() + 5_000;
        while (System.currentTimeMillis() < deadline) {
            try {
                calls.ask(SessionProtocol.ONLINE, Map.of(), Duration.ofMillis(500)).join();
                return;
            } catch (CompletionException nobodyYet) {
                Thread.sleep(50);
            }
        }
        throw new AssertionError("No sessions instance answered within 5 seconds");
    }

    private SessionEndpoint instance(Connection connection, String name, Runnable onDeposed) throws Exception {
        return new SessionEndpoint(connection, prefix, new LeaseBook(10_000, 10_000, System::currentTimeMillis),
                Executors.newScheduledThreadPool(2), 10_000,
                OwnerLease.open(connection, prefix, "sessions", name, OWNER_TTL, 1), onDeposed);
    }

    private CompletableFuture<Map<String, String>> claim(SessionCalls calls, UUID player, long wait) {
        return calls.ask(SessionProtocol.CLAIM, Map.of(
                SessionProtocol.PLAYER, player.toString(),
                SessionProtocol.SERVER, calls.origin(),
                SessionProtocol.WAIT, String.valueOf(wait)), TIMEOUT.plusMillis(wait));
    }

    private Connection connect() throws Exception {
        final Connection connection = Nats.connect(url);
        connections.add(connection);
        return connection;
    }
}
