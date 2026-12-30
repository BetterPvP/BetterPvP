package me.mykindos.betterpvp.proxy.network;

import com.velocitypowered.api.event.Continuation;
import com.velocitypowered.api.event.EventTask;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.ServerConnectedEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import com.velocitypowered.api.proxy.server.ServerInfo;
import com.velocitypowered.api.scheduler.ScheduledTask;
import com.velocitypowered.api.scheduler.Scheduler;
import io.nats.client.Connection;
import io.nats.client.Nats;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import me.mykindos.betterpvp.network.protocol.PlayerRoster;
import me.mykindos.betterpvp.network.protocol.RolloutMessages;
import me.mykindos.betterpvp.network.protocol.Subjects;
import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import me.mykindos.betterpvp.sessions.ProxySessions;
import me.mykindos.betterpvp.sessions.SessionCalls;
import me.mykindos.betterpvp.sessions.SessionProtocol;
import me.mykindos.betterpvp.sessions.service.LeaseBook;
import me.mykindos.betterpvp.service.lease.OwnerLease;
import me.mykindos.betterpvp.sessions.service.SessionEndpoint;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.helpers.NOPLogger;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationHandler;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Two proxies sharing a real NATS server, the way two Velocity pods behind one load balancer would. */
@DisplayName("Two proxies on one network")
class TwoProxiesTest {

    private static final Logger LOG = NOPLogger.NOP_LOGGER;
    private static final AtomicInteger NETWORKS = new AtomicInteger();

    private static GenericContainer<?> nats;
    private static String url;

    private final List<Connection> connections = new ArrayList<>();
    private final String prefix = "proxies" + NETWORKS.incrementAndGet();
    private SessionEndpoint sessions;

    /** One proxy's network side, with nothing of Velocity. */
    private class Proxy {
        final ProxyBus bus;
        final PlayerPresence presence;
        final NetworkLogins logins;

        Proxy(String name, Duration staleAfter) throws Exception {
            final Connection connection = connect();
            bus = new ProxyBus(connection, prefix, name, LOG);
            presence = new PlayerPresence(bus, new PlayerRoster(staleAfter, System::currentTimeMillis));
            presence.start();
            logins = new NetworkLogins(new ServiceSessions(new ProxySessions(new SessionCalls(connection, prefix, name))),
                    presence, LOG);
            bus.flush(Duration.ofSeconds(5));
        }

        NetworkLogins.Verdict join(UUID player) {
            return logins.login(player, "Player").join();
        }
    }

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

    @AfterEach
    void tearDown() throws InterruptedException {
        if (sessions != null) {
            sessions.close();
        }
        for (Connection connection : connections) {
            connection.close();
        }
    }

    @Test
    @DisplayName("with two proxies, a player is never online twice")
    void neverOnlineTwice() throws Exception {
        startSessions(Duration.ofSeconds(15));
        final Proxy first = new Proxy("proxy-a", Duration.ofSeconds(15));
        final Proxy second = new Proxy("proxy-b", Duration.ofSeconds(15));
        final UUID player = UUID.randomUUID();

        assertEquals(NetworkLogins.Verdict.ACCEPTED, first.join(player));
        eventually(() -> second.presence.elsewhere(player).isPresent());
        assertEquals(NetworkLogins.Verdict.ONLINE_ELSEWHERE, second.join(player),
                "the network player list keeps them off the second proxy");

        first.logins.logout(player).join();
        eventually(() -> second.presence.elsewhere(player).isEmpty());
        assertEquals(NetworkLogins.Verdict.ACCEPTED, second.join(player));
    }

    @Test
    @DisplayName("two proxies letting the same player in at the same moment let them in once")
    void simultaneousLoginsLandOnce() throws Exception {
        startSessions(Duration.ofSeconds(15));
        final Proxy first = new Proxy("proxy-a", Duration.ofSeconds(15));
        final Proxy second = new Proxy("proxy-b", Duration.ofSeconds(15));

        for (int round = 0; round < 20; round++) {
            final UUID player = UUID.randomUUID();
            final CountDownLatch go = new CountDownLatch(1);
            final CompletableFuture<NetworkLogins.Verdict> one = CompletableFuture.supplyAsync(() -> {
                await(go);
                return first.join(player);
            });
            final CompletableFuture<NetworkLogins.Verdict> two = CompletableFuture.supplyAsync(() -> {
                await(go);
                return second.join(player);
            });
            go.countDown();

            final long accepted = List.of(one.join(), two.join()).stream()
                    .filter(NetworkLogins.Verdict.ACCEPTED::equals)
                    .count();
            assertEquals(1, accepted, "round " + round);
        }
    }

    @Test
    @DisplayName("restarting one proxy reconnects its players through the other")
    void restartHandsPlayersOver() throws Exception {
        startSessions(Duration.ofSeconds(15));
        final Proxy first = new Proxy("proxy-a", Duration.ofSeconds(15));
        final Proxy second = new Proxy("proxy-b", Duration.ofSeconds(15));
        final UUID alex = UUID.randomUUID();
        final UUID sam = UUID.randomUUID();
        first.join(alex);
        first.join(sam);
        eventually(() -> second.presence.elsewhere(alex).isPresent() && second.presence.elsewhere(sam).isPresent());

        first.logins.shutdown();
        first.bus.flush(Duration.ofSeconds(5));

        eventually(() -> second.presence.elsewhere(alex).isEmpty() && second.presence.elsewhere(sam).isEmpty());
        assertEquals(NetworkLogins.Verdict.ACCEPTED, second.join(alex));
        assertEquals(NetworkLogins.Verdict.ACCEPTED, second.join(sam));
    }

    @Test
    @DisplayName("a proxy that dies without stopping cleanly stops holding its players once it goes quiet")
    void crashedProxyLetsGo() throws Exception {
        startSessions(Duration.ofSeconds(1));
        final Proxy first = new Proxy("proxy-a", Duration.ofSeconds(15));
        final Proxy second = new Proxy("proxy-b", Duration.ofSeconds(1));
        final UUID player = UUID.randomUUID();
        first.join(player);
        eventually(() -> second.presence.elsewhere(player).isPresent());

        // proxy-a never says goodbye and stops sending its roster and heartbeat, while proxy-b keeps beating.
        final long quietUntil = System.nanoTime() + Duration.ofMillis(1_500).toNanos();
        while (System.nanoTime() < quietUntil) {
            second.logins.heartbeat();
            Thread.sleep(200);
        }

        assertEquals(NetworkLogins.Verdict.ACCEPTED, second.join(player));
    }

    @Test
    @DisplayName("when sessions cannot be asked, nobody is let in")
    void unreachableSessionsRefuse() throws Exception {
        // No sessions service is running, so the login is never answered.
        final Proxy proxy = new Proxy("proxy-a", Duration.ofSeconds(15));

        assertEquals(NetworkLogins.Verdict.UNAVAILABLE, proxy.join(UUID.randomUUID()));
        assertTrue(proxy.presence.here().isEmpty(), "a refused player is never announced");
    }

    @Test
    @DisplayName("a joining player is sent where Placement picks for them, and nowhere when Placement is silent")
    void firstServerComesFromPlacement() throws Exception {
        final Proxy proxy = new Proxy("proxy-a", Duration.ofSeconds(15));
        final FirstServers firstServers = new FirstServers(proxy.bus, LOG);
        final UUID player = UUID.randomUUID();

        assertEquals(Optional.empty(), firstServers.serverFor(player).join());

        final EnvelopeCodec codec = new EnvelopeCodec();
        final Connection placement = connect();
        final List<Map<String, String>> asked = new ArrayList<>();
        placement.createDispatcher(message -> {
            try {
                final NetworkEnvelope request = codec.decode(message.getData());
                asked.add(request.getPayload());
                placement.publish(message.getReplyTo(), codec.encode(new NetworkEnvelope(PlacementMessages.JOIN,
                        "placement", request.getCorrelationId(), true, Map.of(PlacementMessages.SERVER, "camp-3",
                        PlacementMessages.SITE, "camp", PlacementMessages.OUTCOME, PlacementMessages.PLACED))));
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        }).subscribe(Subjects.bus(prefix, PlacementMessages.JOIN), "placement");
        placement.flush(Duration.ofSeconds(5));

        assertEquals(Optional.of("camp-3"), firstServers.serverFor(player).join());
        assertEquals(Map.of(PlacementMessages.PLAYER, player.toString(), PlacementMessages.ASKER, "proxy-a"),
                asked.get(0));
    }

    @Test
    @DisplayName("while a server starts for a joining player Placement is asked again, until it is up, too late, or they left")
    void waitsForAServerThatIsStarting() throws Exception {
        final Proxy proxy = new Proxy("proxy-a", Duration.ofSeconds(15));
        final EnvelopeCodec codec = new EnvelopeCodec();
        final Connection placement = connect();
        final AtomicInteger asked = new AtomicInteger();
        final AtomicInteger readyAt = new AtomicInteger(3);
        placement.createDispatcher(message -> {
            try {
                final Map<String, String> answer = asked.incrementAndGet() >= readyAt.get()
                        ? Map.of(PlacementMessages.SERVER, "spawn-1", PlacementMessages.OUTCOME, PlacementMessages.ALLOCATED)
                        : Map.of(PlacementMessages.OUTCOME, PlacementMessages.UNAVAILABLE, PlacementMessages.STARTING, "true");
                placement.publish(message.getReplyTo(), codec.encode(new NetworkEnvelope(PlacementMessages.JOIN,
                        "placement", codec.decode(message.getData()).getCorrelationId(), true, answer)));
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        }).subscribe(Subjects.bus(prefix, PlacementMessages.JOIN), "placement");
        placement.flush(Duration.ofSeconds(5));

        final Set<String> known = ConcurrentHashMap.newKeySet();
        final FirstServers patient = new FirstServers(proxy.bus, LOG, Duration.ofMillis(10), Duration.ofSeconds(30));
        final CompletableFuture<Optional<String>> unknown = patient.awaitServerFor(UUID.randomUUID(), known::contains, () -> true);
        eventually(() -> asked.get() > readyAt.get());
        assertFalse(unknown.isDone(), "the proxy doesn't know the server yet");
        known.add("spawn-1");
        assertEquals(Optional.of("spawn-1"), unknown.join());

        asked.set(0);
        assertEquals(Optional.of("spawn-1"), patient.awaitServerFor(UUID.randomUUID(), known::contains, () -> true).join());
        assertEquals(3, asked.get());

        asked.set(readyAt.get());
        final AtomicInteger checks = new AtomicInteger();
        final FirstServers steady = new FirstServers(proxy.bus, LOG, Duration.ofSeconds(1), Duration.ofSeconds(30));
        steady.awaitServerFor(UUID.randomUUID(), name -> checks.incrementAndGet() == 3, () -> true).join();
        assertEquals(readyAt.get() + 1, asked.get(), "Placement holds a slot for every ask, so it isn't asked for each check");

        readyAt.set(Integer.MAX_VALUE);
        asked.set(0);
        assertEquals(Optional.empty(), patient.awaitServerFor(UUID.randomUUID(), known::contains, () -> false).join());
        assertEquals(1, asked.get(), "nobody is asked for once the player left");

        final FirstServers hasty = new FirstServers(proxy.bus, LOG, Duration.ofMillis(10), Duration.ofMillis(200));
        assertEquals(Optional.empty(), hasty.awaitServerFor(UUID.randomUUID(), known::contains, () -> true).join());
    }

    @Test
    @DisplayName("a second connection turned away for an online player leaves them on the network roster")
    void turnedAwayConnectionKeepsPlayerOnline() throws Exception {
        startSessions(Duration.ofSeconds(15));
        final Proxy proxy = new Proxy("proxy-a", Duration.ofSeconds(15));
        final UUID player = UUID.randomUUID();
        assertEquals(NetworkLogins.Verdict.ACCEPTED, proxy.join(player));

        final Player connected = player(player);
        final AtomicReference<Player> registered = new AtomicReference<>(connected);
        final NetworkListener listener = new NetworkListener(proxyServer(registered), proxy.logins,
                new FirstServers(proxy.bus, LOG), LOG);

        // Velocity fires a disconnect for the connection it turned away, while the first one stays registered.
        run(listener.onDisconnect(new DisconnectEvent(player(player), DisconnectEvent.LoginStatus.CONFLICTING_LOGIN)));
        assertEquals(List.of(player), online());
        assertTrue(proxy.presence.here().containsKey(player));

        registered.set(null);
        run(listener.onDisconnect(new DisconnectEvent(connected, DisconnectEvent.LoginStatus.SUCCESSFUL_LOGIN)));
        assertEquals(List.of(), online());
    }

    @Test
    @DisplayName("the network roster names the server the proxy connected each player to")
    void rosterNamesTheConnectedServer() throws Exception {
        startSessions(Duration.ofSeconds(15));
        final Proxy proxy = new Proxy("proxy-a", Duration.ofSeconds(15));
        final UUID player = UUID.randomUUID();
        proxy.join(player);
        final Player connected = player(player);
        final NetworkListener listener = new NetworkListener(proxyServer(new AtomicReference<>(connected)),
                proxy.logins, new FirstServers(proxy.bus, LOG), LOG);

        final SessionCalls staff = new SessionCalls(connect(), prefix, "staff");
        listener.onServerConnected(new ServerConnectedEvent(connected, server("spawn-1"), null));
        eventually(() -> whereabouts(staff)
                .equals(List.of(new PlayerWhereabouts(player, "Player", "proxy-a", "spawn-1"))));
    }

    @Test
    @DisplayName("Placement's outdated notice closes the proxy it names and leaves the other open")
    void outdatedNoticeClosesOnlyTheNamedProxy() throws Exception {
        final Proxy first = new Proxy("proxy-a", Duration.ofSeconds(15));
        final Proxy second = new Proxy("proxy-b", Duration.ofSeconds(15));
        final ProxyDrain firstDrain = new ProxyDrain(new Object(), scheduling(), "proxy-a", 120,
                Optional.empty(), () -> { }, 35, LOG);
        final ProxyDrain secondDrain = new ProxyDrain(new Object(), scheduling(), "proxy-b", 120,
                Optional.empty(), () -> { }, 35, LOG);
        firstDrain.listen(first.bus);
        secondDrain.listen(second.bus);
        first.bus.flush(Duration.ofSeconds(5));
        second.bus.flush(Duration.ofSeconds(5));

        final Connection placement = connect();
        placement.publish(Subjects.bus(prefix, RolloutMessages.OUTDATED), new EnvelopeCodec().encode(new NetworkEnvelope(
                RolloutMessages.OUTDATED, "placement", null, false, Map.of(RolloutMessages.SERVER, "proxy-a"))));
        placement.flush(Duration.ofSeconds(5));

        eventually(firstDrain::isDraining);
        assertFalse(secondDrain.isDraining());
    }

    /** A Velocity server whose scheduler takes tasks and never runs them, so a countdown only starts. */
    private static ProxyServer scheduling() {
        final ProxyServer proxy = mock(ProxyServer.class);
        final Scheduler scheduler = mock(Scheduler.class);
        final Scheduler.TaskBuilder builder = mock(Scheduler.TaskBuilder.class, RETURNS_SELF);
        when(builder.schedule()).thenReturn(mock(ScheduledTask.class));
        when(scheduler.buildTask(any(), any(Runnable.class))).thenReturn(builder);
        when(proxy.getScheduler()).thenReturn(scheduler);
        return proxy;
    }

    private void startSessions(Duration proxyTimeout) throws Exception {
        final Connection connection = connect();
        sessions = new SessionEndpoint(connection, prefix,
                new LeaseBook(10_000, proxyTimeout.toMillis(), System::currentTimeMillis),
                Executors.newScheduledThreadPool(2), 10_000,
                OwnerLease.open(connection, prefix, "sessions", "sessions", Duration.ofSeconds(6), 1), () -> { });
        sessions.start();
        connection.flush(Duration.ofSeconds(5));
    }

    private Connection connect() throws Exception {
        final Connection connection = Nats.connect(url);
        connections.add(connection);
        return connection;
    }

    private List<UUID> online() throws Exception {
        return whereabouts(new SessionCalls(connect(), prefix, "staff")).stream()
                .map(PlayerWhereabouts::getPlayer)
                .toList();
    }

    private static List<PlayerWhereabouts> whereabouts(SessionCalls staff) {
        return staff.ask(SessionProtocol.ONLINE, Map.of(), Duration.ofSeconds(5))
                .thenApply(answer -> PlayerWhereabouts.decode(answer.getOrDefault(SessionProtocol.PLAYERS, "")))
                .join();
    }

    private static RegisteredServer server(String name) {
        final ServerInfo info = new ServerInfo(name, InetSocketAddress.createUnresolved(name, 25565));
        return fake(RegisteredServer.class, (self, method, args) -> method.getName().equals("getServerInfo")
                ? info
                : identity(self, method.getName(), args));
    }

    private static void run(EventTask task) throws Exception {
        if (task == null) {
            return;
        }
        final CompletableFuture<Void> done = new CompletableFuture<>();
        task.execute(new Continuation() {
            @Override
            public void resume() {
                done.complete(null);
            }

            @Override
            public void resumeWithException(Throwable exception) {
                done.completeExceptionally(exception);
            }
        });
        done.get(5, TimeUnit.SECONDS);
    }

    private static Player player(UUID id) {
        return fake(Player.class, (self, method, args) -> switch (method.getName()) {
            case "getUniqueId" -> id;
            case "getUsername" -> "Player";
            default -> identity(self, method.getName(), args);
        });
    }

    /** A proxy server that only knows which connection is registered for an account. */
    private static ProxyServer proxyServer(AtomicReference<Player> registered) {
        return fake(ProxyServer.class, (self, method, args) -> method.getName().equals("getPlayer")
                && args[0] instanceof UUID id
                ? Optional.ofNullable(registered.get()).filter(player -> player.getUniqueId().equals(id))
                : identity(self, method.getName(), args));
    }

    private static Object identity(Object self, String method, Object[] args) {
        return switch (method) {
            case "equals" -> self == args[0];
            case "hashCode" -> System.identityHashCode(self);
            case "toString" -> "fake";
            default -> throw new UnsupportedOperationException(method);
        };
    }

    @SuppressWarnings("unchecked")
    private static <T> T fake(Class<T> type, InvocationHandler handler) {
        // The inner Proxy class takes the simple name.
        return (T) java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static void eventually(BooleanSupplier condition) throws InterruptedException {
        final long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(20);
        }
        fail("the condition did not hold within 5s");
    }
}
