package me.mykindos.betterpvp.placement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Reading and allocating camp servers through Agones")
class AgonesServerPoolTest {

    private static final String BACK_TO_ZERO =
            "{\"metadata\":{\"resourceVersion\":\"7\",\"annotations\":{\"betterpvp.net/wanted-at\":null}},\"spec\":{\"replicas\":0}}";

    private final ObjectMapper mapper = new ObjectMapper();
    private FakeKubernetes kubernetes;
    private AgonesServerPool pool;

    @BeforeEach
    void setUp() throws IOException {
        kubernetes = new FakeKubernetes();
        pool = new AgonesServerPool(HttpClient.newHttpClient(), kubernetes.url(), "games", () -> "secret-token",
                Map.of("camp", new AgonesServerPool.Fleet("camp", "camp-slots")));
    }

    /** A pool with one fleet that scales from zero. */
    private AgonesServerPool poolOf(String role, boolean replacedOnRollout, Duration unwantedAfter) {
        return new AgonesServerPool(HttpClient.newHttpClient(), kubernetes.url(), "games", () -> "secret-token",
                Map.of(role, new AgonesServerPool.Fleet(role, "camp-slots", true, replacedOnRollout, unwantedAfter)));
    }

    private JsonNode lastFleetPatch() throws IOException {
        final String patch = kubernetes.fleetPatches.getLast();
        return mapper.readTree(patch.substring(patch.indexOf(' ')));
    }

    @AfterEach
    void tearDown() {
        kubernetes.close();
    }

    @Test
    @DisplayName("allocated servers report their free slots from the counter, and others are left out")
    void readsCounters() throws IOException {
        kubernetes.addServer("camp-a", "Allocated", 3, 10);
        kubernetes.addServer("camp-b", "Allocated", 10, 10);
        kubernetes.addServer("camp-c", "Ready", 0, 10);
        kubernetes.addServer("camp-d", "Shutdown", 0, 10);

        final List<ServerPool.Slots> servers = pool.servers("camp");

        assertEquals(List.of(new ServerPool.Slots("camp-a", 7), new ServerPool.Slots("camp-b", 0)), servers);
        assertEquals("labelSelector=agones.dev%2Ffleet%3Dcamp", kubernetes.listQueries.get(0));
        assertEquals("Bearer secret-token", kubernetes.authorizations.get(0));
    }

    @Test
    @DisplayName("an allocation asks the role's fleet for a Ready server and answers its name")
    void allocates() throws IOException {
        kubernetes.addServer("camp-c", "Ready", 0, 10);

        assertEquals(Optional.of("camp-c"), pool.allocate("camp"));
        final String body = kubernetes.allocationBodies.get(0);
        assertTrue(body.contains("\"kind\":\"GameServerAllocation\""), body);
        assertTrue(body.contains("\"agones.dev/fleet\":\"camp\""), body);
        assertTrue(body.contains("\"gameServerState\":\"Ready\""), body);
    }

    @Test
    @DisplayName("an allocation Agones cannot fill is empty")
    void allocationCanFail() throws IOException {
        assertTrue(pool.allocate("camp").isEmpty());
    }

    @Test
    @DisplayName("a fleet that scales from zero starts a server when none is Ready, and goes back to zero once it is taken")
    void scalesFromZero() throws IOException {
        final AgonesServerPool events = poolOf("event", true, null);

        assertTrue(events.allocate("event").isEmpty());
        assertEquals(List.of("event {\"spec\":{\"replicas\":1}}"), kubernetes.fleetPatches);

        kubernetes.addServer("event-a", "Ready", 0, 200, Map.of("agones.dev/fleet", "event"));
        assertEquals(Optional.of("event-a"), events.allocate("event"));
        assertEquals(List.of("event {\"spec\":{\"replicas\":1}}", "event {\"spec\":{\"replicas\":0}}"),
                kubernetes.fleetPatches);
    }

    @Test
    @DisplayName("starting ahead of time leaves a fleet alone that is starting a server or replacing an old one")
    void startsAheadOfTimeOnlyFromZero() throws IOException {
        final AgonesServerPool events = poolOf("event", true, null);
        kubernetes.addFleet("event", 0, "new");
        events.start("event");
        assertEquals(List.of("event {\"spec\":{\"replicas\":1}}"), kubernetes.fleetPatches);

        kubernetes.fleets.clear();
        kubernetes.addSurgedFleet("event", 2, "new", "0");
        events.start("event");
        assertEquals(1, kubernetes.fleetPatches.size());
    }

    @Test
    @DisplayName("a server that was started goes again once nobody has asked for it for a while")
    void stopsWhatNobodyWants() throws IOException {
        final AgonesServerPool builds = poolOf("build", false, Duration.ofMinutes(5));
        builds.allocate("build");
        final JsonNode started = lastFleetPatch();
        assertEquals(1, started.path("spec").path("replicas").asInt());
        assertFalse(started.path("metadata").path("annotations").path(AgonesServerPool.WANTED_AT).asText().isEmpty());
        kubernetes.fleetPatches.clear();

        kubernetes.addWantedFleet("build", 1, "server:new", Instant.now().minusSeconds(60));
        builds.outdated();
        assertTrue(kubernetes.fleetPatches.isEmpty(), "it was stopped while someone waits for it");

        kubernetes.fleets.clear();
        kubernetes.addWantedFleet("build", 1, "server:new", Instant.now().minusSeconds(301));
        builds.outdated();
        assertEquals(mapper.readTree(BACK_TO_ZERO), lastFleetPatch());
    }

    @Test
    @DisplayName("a fleet left alone by rollouts keeps its older server in use, and starts none beside it")
    void rolloutLeavesTheServerInUse() throws IOException {
        final AgonesServerPool builds = poolOf("build", false, Duration.ofMinutes(5));
        kubernetes.addFleet("build", 0, "server:new");
        kubernetes.addSet("build", "build-old", "server:old", "2026-11-28T10:00:00Z", 0, 1);
        kubernetes.addSet("build", "build-new", "server:new", "2026-11-28T10:05:00Z", 0, 0);
        kubernetes.addServer("build-a", "Allocated", 1, 50,
                Map.of("agones.dev/fleet", "build", "agones.dev/gameserverset", "build-old"));

        assertEquals(List.of(), builds.outdated());
        assertTrue(kubernetes.fleetPatches.isEmpty());
        assertEquals(List.of(new ServerPool.Slots("build-a", 49)), builds.servers("build"));
    }

    @Test
    @DisplayName("an ordinary fleet is never scaled by Placement")
    void ordinaryFleetsAreLeftAlone() throws IOException {
        pool.allocate("camp");
        kubernetes.addServer("camp-c", "Ready", 0, 10);
        pool.allocate("camp");
        assertTrue(kubernetes.fleetPatches.isEmpty());
    }

    @Test
    @DisplayName("a role with no fleet configured is an error, not an empty pool")
    void unknownRole() {
        assertThrows(IOException.class, () -> pool.servers("dungeon"));
    }

    @Test
    @DisplayName("a named Ready server is allocated through its own label, and an Allocated one is left as it is")
    void allocatesByName() throws IOException {
        kubernetes.addServer("camp-x", "Ready", 0, 10, Map.of("agones.dev/fleet", "camp", "agones.dev/sdk-label", "camp-1"));
        kubernetes.addServer("camp-y", "Ready", 0, 10, Map.of("agones.dev/fleet", "camp", "agones.dev/sdk-label", "camp-2"));
        kubernetes.addServer("camp-z", "Allocated", 1, 10);

        assertTrue(pool.allocateServer("camp-y"));
        assertTrue(kubernetes.allocationBodies.get(0).contains("\"agones.dev/sdk-label\":\"camp-2\""));
        assertEquals(List.of(new ServerPool.Slots("camp-y", 10), new ServerPool.Slots("camp-z", 9)),
                pool.servers("camp"));

        assertTrue(pool.allocateServer("camp-z"));
        assertEquals(1, kubernetes.allocationBodies.size());
    }

    @Test
    @DisplayName("a server that does not exist or is shutting down is not allocated")
    void unknownOrStoppingServer() throws IOException {
        kubernetes.addServer("camp-d", "Shutdown", 0, 10, Map.of("agones.dev/sdk-label", "camp-4"));

        assertFalse(pool.allocateServer("nobody"));
        assertFalse(pool.allocateServer("camp-d"));
        assertTrue(kubernetes.allocationBodies.isEmpty());
    }

    @Test
    @DisplayName("a Ready server with no label yet cannot be picked out, so it is an error")
    void unlabelledServer() {
        kubernetes.addServer("camp-c", "Ready", 0, 10);
        assertThrows(IOException.class, () -> pool.allocateServer("camp-c"));
    }

    @Test
    @DisplayName("taking a server from a scale-from-zero fleet keeps the fleet at zero")
    void namedAllocationKeepsScaleFromZeroFleetDown() throws IOException {
        final AgonesServerPool events = poolOf("event", true, null);
        kubernetes.addServer("event-a", "Ready", 0, 200,
                Map.of("agones.dev/fleet", "event", "agones.dev/sdk-label", "event-1"));

        assertTrue(events.allocateServer("event-a"));
        assertEquals(List.of("event {\"spec\":{\"replicas\":0}}"), kubernetes.fleetPatches);
    }

    @Test
    @DisplayName("once the fleet's current set has a server up, servers of an older set are outdated and given nothing")
    void olderSetIsOutdated() throws IOException {
        kubernetes.addFleet("camp", 2, "server:new");
        kubernetes.addSet("camp", "camp-old", "server:old", "2026-11-28T10:00:00Z", 0, 1);
        kubernetes.addSet("camp", "camp-new", "server:new", "2026-11-28T10:05:00Z", 1, 1);
        kubernetes.addServerIn("camp-old", "camp-a", "Allocated");
        kubernetes.addServerIn("camp-new", "camp-b", "Ready");
        kubernetes.addServerIn("camp-new", "camp-c", "Allocated");
        assertEquals(2, pool.servers("camp").size());

        assertEquals(List.of("camp-a"), pool.outdated());

        assertEquals(List.of(new ServerPool.Slots("camp-c", 10)), pool.servers("camp"));
        assertEquals(Optional.of("camp-b"), pool.allocate("camp"));
        assertTrue(kubernetes.allocationBodies.get(0).contains("\"agones.dev/gameserverset\":\"camp-new\""));
    }

    @Test
    @DisplayName("nothing is outdated while the current set is still starting its servers")
    void waitsForTheCurrentSet() throws IOException {
        kubernetes.addFleet("camp", 2, "server:new");
        kubernetes.addSet("camp", "camp-old", "server:old", "2026-11-28T10:00:00Z", 0, 1);
        kubernetes.addSet("camp", "camp-new", "server:new", "2026-11-28T10:05:00Z", 0, 0);
        kubernetes.addServerIn("camp-old", "camp-a", "Allocated");

        assertEquals(List.of(), pool.outdated());
        assertEquals(List.of(new ServerPool.Slots("camp-a", 10)), pool.servers("camp"));
    }

    @Test
    @DisplayName("a fleet of exactly one held by an older Allocated server runs one more until a current one is up")
    void fullFleetSurges() throws IOException {
        kubernetes.addFleet("camp", 1, "server:new");
        kubernetes.addSet("camp", "camp-old", "server:old", "2026-11-28T10:00:00Z", 0, 1);
        kubernetes.addSet("camp", "camp-new", "server:new", "2026-11-28T10:05:00Z", 0, 0);
        kubernetes.addServerIn("camp-old", "camp-a", "Allocated");

        assertEquals(List.of(), pool.outdated(), "players were told to move with no current server to go to");
        assertPatch(kubernetes.fleetPatches, "camp", "{\"metadata\":{\"annotations\":{\"betterpvp.net/surge-from\":\"1\"}},"
                + "\"spec\":{\"replicas\":2}}");
        assertEquals(List.of(new ServerPool.Slots("camp-a", 10)), pool.servers("camp"));
    }

    @Test
    @DisplayName("an autoscaled fleet at its most gets one more allowed, rather than more replicas its autoscaler would undo")
    void autoscaledFleetSurges() throws IOException {
        kubernetes.addFleet("camp", 1, "server:new");
        kubernetes.addAutoscaler("camp", 1);
        kubernetes.addSet("camp", "camp-old", "server:old", "2026-11-28T10:00:00Z", 0, 1);
        kubernetes.addSet("camp", "camp-new", "server:new", "2026-11-28T10:05:00Z", 0, 0);
        kubernetes.addServerIn("camp-old", "camp-a", "Allocated");

        assertEquals(List.of(), pool.outdated());
        assertPatch(kubernetes.autoscalerPatches, "camp", "{\"metadata\":{\"annotations\":{\"betterpvp.net/surge-from\":\"1\"}},"
                + "\"spec\":{\"policy\":{\"buffer\":{\"maxReplicas\":2}}}}");
        assertTrue(kubernetes.fleetPatches.isEmpty());
    }

    @Test
    @DisplayName("once the current server is up the older one is outdated, and the fleet goes back to its size after")
    void surgeEnds() throws IOException {
        kubernetes.addSurgedFleet("camp", 2, "server:new", "1");
        kubernetes.addSet("camp", "camp-old", "server:old", "2026-11-28T10:00:00Z", 0, 1);
        kubernetes.addSet("camp", "camp-new", "server:new", "2026-11-28T10:05:00Z", 1, 0);
        kubernetes.addServerIn("camp-old", "camp-a", "Allocated");
        kubernetes.addServerIn("camp-new", "camp-b", "Ready");

        assertEquals(List.of("camp-a"), pool.outdated());
        assertTrue(kubernetes.fleetPatches.isEmpty(), "the surge ended while the older server still runs");

        kubernetes.gameServers.removeIf(server -> server.toString().contains("camp-a"));
        assertEquals(List.of(), pool.outdated());
        assertPatch(kubernetes.fleetPatches, "camp", "{\"metadata\":{\"annotations\":{\"betterpvp.net/surge-from\":null}},"
                + "\"spec\":{\"replicas\":1}}");
    }

    @Test
    @DisplayName("after a rollback the set matching the fleet's template is current, though a newer one exists")
    void rollbackKeepsTheMatchingSet() throws IOException {
        kubernetes.addFleet("camp", 2, "server:old");
        kubernetes.addSet("camp", "camp-old", "server:old", "2026-11-28T10:00:00Z", 1, 0);
        kubernetes.addSet("camp", "camp-new", "server:new", "2026-11-28T10:05:00Z", 0, 1);
        kubernetes.addServerIn("camp-old", "camp-a", "Ready");
        kubernetes.addServerIn("camp-new", "camp-b", "Allocated");

        assertEquals(List.of("camp-b"), pool.outdated());
    }

    @Test
    @DisplayName("two old proxies with players get a third proxy, through the ProxyFleet, before either is told to close")
    void fullProxiesSurge() throws IOException {
        kubernetes.addProxyFleet(2, "proxy:new");
        kubernetes.addSet("proxy", "proxy-old", "proxy:old", "2026-11-28T10:00:00Z", 0, 2);
        kubernetes.addSet("proxy", "proxy-new", "proxy:new", "2026-11-28T10:05:00Z", 0, 0);
        kubernetes.addProxyIn("proxy-old", "proxy-a", "Allocated");
        kubernetes.addProxyIn("proxy-old", "proxy-b", "Allocated");

        assertEquals(List.of(), pool.outdated());
        assertPatch(kubernetes.proxyFleetPatches, "proxy",
                "{\"metadata\":{\"annotations\":{\"betterpvp.net/surge-from\":\"2\"}},\"spec\":{\"replicas\":3}}");
        assertTrue(kubernetes.fleetPatches.isEmpty(), "the proxy fleet was patched, which Shulker would undo");
    }

    @Test
    @DisplayName("once a current proxy is up, old proxies are told to close one at a time")
    void proxiesCloseOneAtATime() throws IOException {
        kubernetes.addProxyFleet(2, "proxy:new");
        kubernetes.addSet("proxy", "proxy-old", "proxy:old", "2026-11-28T10:00:00Z", 0, 2);
        kubernetes.addSet("proxy", "proxy-new", "proxy:new", "2026-11-28T10:05:00Z", 1, 0);
        kubernetes.addProxyIn("proxy-old", "proxy-b", "Allocated");
        kubernetes.addProxyIn("proxy-old", "proxy-a", "Allocated");
        kubernetes.addProxyIn("proxy-new", "proxy-c", "Ready");

        assertEquals(List.of("proxy-a"), pool.outdated());
        assertEquals(List.of("proxy-a"), pool.outdated(), "the proxy told to close changed between checks");

        kubernetes.gameServers.removeIf(server -> server.toString().contains("proxy-a"));
        assertEquals(List.of("proxy-b"), pool.outdated());
    }

    /** A single patch to {@code name} whose body is the same JSON as {@code body}, whatever the key order. */
    private static void assertPatch(List<String> patches, String name, String body) throws IOException {
        assertEquals(1, patches.size(), patches.toString());
        final String patch = patches.get(0);
        assertEquals(name, patch.substring(0, patch.indexOf(' ')));
        final ObjectMapper mapper = new ObjectMapper();
        assertEquals(mapper.readTree(body), mapper.readTree(patch.substring(patch.indexOf(' ') + 1)));
    }
}
