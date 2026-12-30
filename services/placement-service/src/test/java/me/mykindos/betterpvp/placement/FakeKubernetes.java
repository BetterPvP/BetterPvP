package me.mykindos.betterpvp.placement;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The Agones calls Placement makes, answered from memory. Allocating turns the next Ready server into an
 * Allocated one, the way Agones does.
 */
class FakeKubernetes implements AutoCloseable {

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpServer server;

    final List<Map<String, Object>> gameServers = new CopyOnWriteArrayList<>();
    final List<Map<String, Object>> fleets = new CopyOnWriteArrayList<>();
    final List<Map<String, Object>> autoscalers = new CopyOnWriteArrayList<>();
    final List<Map<String, Object>> proxyFleets = new CopyOnWriteArrayList<>();
    /** Each ProxyFleet patch as {@code <proxy fleet> <body>}. */
    final List<String> proxyFleetPatches = new CopyOnWriteArrayList<>();
    /** Each autoscaler patch as {@code <autoscaler> <body>}. */
    final List<String> autoscalerPatches = new CopyOnWriteArrayList<>();
    final List<Map<String, Object>> gameServerSets = new CopyOnWriteArrayList<>();
    final List<String> allocationBodies = new CopyOnWriteArrayList<>();
    final List<String> listQueries = new CopyOnWriteArrayList<>();
    final List<String> authorizations = new CopyOnWriteArrayList<>();
    /** Each fleet patch as {@code <fleet> <body>}. */
    final List<String> fleetPatches = new CopyOnWriteArrayList<>();

    FakeKubernetes() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/apis/agones.dev/v1/namespaces/games/gameservers", this::list);
        server.createContext("/apis/allocation.agones.dev/v1/namespaces/games/gameserverallocations", this::allocate);
        server.createContext("/apis/agones.dev/v1/namespaces/games/fleets/", this::fleet);
        server.createContext("/apis/agones.dev/v1/namespaces/games/fleets",
                exchange -> respond(exchange, Map.of("items", fleets)));
        server.createContext("/apis/autoscaling.agones.dev/v1/namespaces/games/fleetautoscalers", exchange -> {
            final String path = exchange.getRequestURI().getPath();
            if ("PATCH".equals(exchange.getRequestMethod())) {
                autoscalerPatches.add(path.substring(path.lastIndexOf('/') + 1) + " "
                        + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                respond(exchange, Map.of());
            } else {
                respond(exchange, Map.of("items", autoscalers));
            }
        });
        server.createContext("/apis/shulkermc.io/v1alpha1/namespaces/games/proxyfleets", exchange -> {
            final String path = exchange.getRequestURI().getPath();
            if ("PATCH".equals(exchange.getRequestMethod())) {
                proxyFleetPatches.add(path.substring(path.lastIndexOf('/') + 1) + " "
                        + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                respond(exchange, Map.of());
            } else {
                respond(exchange, Map.of("items", proxyFleets));
            }
        });
        server.createContext("/apis/agones.dev/v1/namespaces/games/gameserversets",
                exchange -> respond(exchange, Map.of("items", gameServerSets)));
        server.start();
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    void addServer(String name, String state, int count, int capacity) {
        addServer(name, state, count, capacity, Map.of("agones.dev/fleet", "camp"));
    }

    void addServer(String name, String state, int count, int capacity, Map<String, String> labels) {
        gameServers.add(Map.of(
                "metadata", Map.of("name", name, "labels", labels),
                "status", Map.of("state", state,
                        "counters", Map.of("camp-slots", Map.of("count", count, "capacity", capacity)))));
    }

    /** A role fleet as fleet-sync makes it, whose template is just an image. */
    void addFleet(String name, int replicas, String image) {
        fleets.add(Map.of(
                "metadata", Map.of("name", name, "labels", Map.of("betterpvp.net/role", name)),
                "spec", Map.of("replicas", replicas, "template", Map.of("image", image))));
    }

    /** A role fleet carrying the annotation a rollout surge leaves on it. */
    void addSurgedFleet(String name, int replicas, String image, String surgedFrom) {
        fleets.add(Map.of(
                "metadata", Map.of("name", name, "labels", Map.of("betterpvp.net/role", name),
                        "annotations", Map.of(AgonesServerPool.SURGE_FROM, surgedFrom)),
                "spec", Map.of("replicas", replicas, "template", Map.of("image", image))));
    }

    /** A role fleet with a server Placement started, last asked for at {@code wantedAt}. */
    void addWantedFleet(String name, int replicas, String image, Instant wantedAt) {
        fleets.add(Map.of(
                "metadata", Map.of("name", name, "resourceVersion", "7", "labels", Map.of("betterpvp.net/role", name),
                        "annotations", Map.of(AgonesServerPool.WANTED_AT, wantedAt.toString())),
                "spec", Map.of("replicas", replicas, "template", Map.of("image", image))));
    }

    /** The proxy fleet Shulker builds from a ProxyFleet named {@code proxy}, and that ProxyFleet. */
    void addProxyFleet(int replicas, String image) {
        fleets.add(Map.of(
                "metadata", Map.of("name", "proxy", "labels", Map.of("proxyfleet.shulkermc.io/name", "proxy")),
                "spec", Map.of("replicas", replicas, "template", Map.of("image", image))));
        proxyFleets.add(Map.of("metadata", Map.of("name", "proxy"), "spec", Map.of("replicas", replicas)));
    }

    void addProxyIn(String set, String name, String state) {
        addServer(name, state, 0, 10, Map.of("agones.dev/fleet", "proxy", "agones.dev/gameserverset", set));
    }

    void addAutoscaler(String fleet, int maxReplicas) {
        autoscalers.add(Map.of(
                "metadata", Map.of("name", fleet),
                "spec", Map.of("fleetName", fleet, "policy", Map.of("buffer", Map.of("maxReplicas", maxReplicas)))));
    }

    void addSet(String fleet, String name, String image, String created, int ready, int allocated) {
        gameServerSets.add(Map.of(
                "metadata", Map.of("name", name, "creationTimestamp", created,
                        "labels", Map.of("agones.dev/fleet", fleet)),
                "spec", Map.of("template", Map.of("image", image)),
                "status", Map.of("readyReplicas", ready, "allocatedReplicas", allocated)));
    }

    void addServerIn(String set, String name, String state) {
        addServer(name, state, 0, 10, Map.of("agones.dev/fleet", "camp", "agones.dev/gameserverset", set));
    }

    private void list(HttpExchange exchange) throws IOException {
        final String path = exchange.getRequestURI().getPath();
        final String named = path.substring(path.indexOf("/gameservers") + "/gameservers".length());
        if (!named.isEmpty()) {
            for (Map<String, Object> candidate : gameServers) {
                if (("/" + nameOf(candidate)).equals(named)) {
                    respond(exchange, candidate);
                    return;
                }
            }
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
            return;
        }
        listQueries.add(exchange.getRequestURI().getRawQuery());
        authorizations.add(String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
        respond(exchange, Map.of("items", gameServers));
    }

    private synchronized void allocate(HttpExchange exchange) throws IOException {
        final String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        allocationBodies.add(body);
        final Map<String, Object> matchLabels = mapper.convertValue(
                mapper.readTree(body).path("spec").path("selectors").path(0).path("matchLabels"),
                new TypeReference<Map<String, Object>>() { });

        for (int i = 0; i < gameServers.size(); i++) {
            final Map<String, Object> candidate = gameServers.get(i);
            @SuppressWarnings("unchecked")
            final Map<String, Object> status = (Map<String, Object>) candidate.get("status");
            @SuppressWarnings("unchecked")
            final Map<String, Object> labels =
                    (Map<String, Object>) ((Map<String, Object>) candidate.get("metadata")).get("labels");
            if ("Ready".equals(status.get("state")) && labels.entrySet().containsAll(matchLabels.entrySet())) {
                final String name = nameOf(candidate);
                gameServers.set(i, Map.of("metadata", candidate.get("metadata"),
                        "status", Map.of("state", "Allocated", "counters", status.get("counters"))));
                respond(exchange, Map.of("status", Map.of("state", "Allocated", "gameServerName", name)));
                return;
            }
        }
        respond(exchange, Map.of("status", Map.of("state", "UnAllocated")));
    }

    @SuppressWarnings("unchecked")
    private static String nameOf(Map<String, Object> gameServer) {
        return (String) ((Map<String, Object>) gameServer.get("metadata")).get("name");
    }

    private void fleet(HttpExchange exchange) throws IOException {
        final String path = exchange.getRequestURI().getPath();
        if ("GET".equals(exchange.getRequestMethod())) {
            respond(exchange, fleets.stream().filter(fleet -> path.endsWith("/" + nameOf(fleet))).findFirst().orElseThrow());
            return;
        }
        fleetPatches.add(path.substring(path.lastIndexOf('/') + 1) + " "
                + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        respond(exchange, Map.of());
    }

    private void respond(HttpExchange exchange, Object body) throws IOException {
        final byte[] bytes = mapper.writeValueAsBytes(body);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
