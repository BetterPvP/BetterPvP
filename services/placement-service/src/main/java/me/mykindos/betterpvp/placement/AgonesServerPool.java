package me.mykindos.betterpvp.placement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Value;
import lombok.extern.java.Log;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Game servers from Agones, read and allocated through the Kubernetes API.
 * <p>
 * A role maps to a fleet and a counter. Allocated servers of the fleet with room on the counter are the ones taking
 * sites, with {@code capacity - count} free slots. Another server is a {@code GameServerAllocation} against the fleet.
 * <p>
 * A fleet whose template changed runs two versions at once: Agones replaces its Ready servers, and leaves Allocated ones
 * in the older GameServerSet until they stop. Once the current set can take players, only its servers are used, and
 * the rest are {@link #outdated()}.
 * <p>
 * Agones counts those Allocated servers against the fleet, so a fleet they fill starts nothing new. Placement then
 * raises the fleet's cap above them by one, and puts it back once the older servers are gone. The cap is the
 * autoscaler's most, the ProxyFleet's replicas for a proxy fleet, or the fleet's replicas otherwise. The value it raised
 * from is kept in the {@value #SURGE_FROM} annotation on whichever of those it raised.
 * <p>
 * A fleet with {@link Fleet#getUnwantedAfter()} keeps the time a server was last asked for in {@value #WANTED_AT} while
 * that server starts. When nobody has asked for that long, the fleet goes back to zero.
 */
@Log
public class AgonesServerPool implements ServerPool {

    static final String SURGE_FROM = "betterpvp.net/surge-from";
    static final String WANTED_AT = "betterpvp.net/wanted-at";
    private static final String PROXY_FLEET = "proxyfleet.shulkermc.io/name";

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http;
    private final String apiUrl;
    private final String namespace;
    private final Supplier<String> token;
    private final Map<String, Fleet> fleets;

    /** The current GameServerSet of each fleet whose current version can take players. */
    private volatile Map<String, String> currentSets = Map.of();

    /**
     * @param token a bearer token for the API, or a supplier of {@code null} for none. Read on every call, since a
     *              projected service account token is rotated on disk.
     */
    public AgonesServerPool(HttpClient http, String apiUrl, String namespace, Supplier<String> token,
                            Map<String, Fleet> fleets) {
        this.http = http;
        this.apiUrl = apiUrl.endsWith("/") ? apiUrl.substring(0, apiUrl.length() - 1) : apiUrl;
        this.namespace = namespace;
        this.token = token;
        this.fleets = Map.copyOf(fleets);
    }

    @Override
    public List<Slots> servers(String role) throws IOException {
        final Fleet fleet = fleet(role);
        final String selector = URLEncoder.encode("agones.dev/fleet=" + fleet.getName(), StandardCharsets.UTF_8);
        final JsonNode list = send(request("/apis/agones.dev/v1/namespaces/" + namespace
                + "/gameservers?labelSelector=" + selector).GET().build());

        final List<Slots> servers = new ArrayList<>();
        for (JsonNode server : list.path("items")) {
            if (!"Allocated".equals(server.path("status").path("state").asText()) || isOutdated(server)) {
                continue;
            }
            final JsonNode counter = server.path("status").path("counters").path(fleet.getCounter());
            if (counter.isMissingNode()) {
                continue;
            }
            servers.add(new Slots(server.path("metadata").path("name").asText(),
                    counter.path("capacity").asInt() - counter.path("count").asInt()));
        }
        return servers;
    }

    @Override
    public Optional<String> allocate(String role) throws IOException {
        final Fleet fleet = fleet(role);
        final Map<String, String> matchLabels = new HashMap<>();
        matchLabels.put("agones.dev/fleet", fleet.getName());
        final String currentSet = currentSets.get(fleet.getName());
        if (currentSet != null) {
            matchLabels.put("agones.dev/gameserverset", currentSet);
        }
        final Map<String, Object> allocation = Map.of(
                "apiVersion", "allocation.agones.dev/v1",
                "kind", "GameServerAllocation",
                "spec", Map.of("selectors", List.of(Map.of(
                        "matchLabels", matchLabels,
                        "gameServerState", "Ready"))));

        final JsonNode answer = send(request("/apis/allocation.agones.dev/v1/namespaces/" + namespace
                + "/gameserverallocations")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(allocation)))
                .build());

        final String state = answer.path("status").path("state").asText();
        if (!"Allocated".equals(state)) {
            if (fleet.isScaleFromZero()) {
                // Nothing is Ready, so start one. The ask after it boots gets it.
                scale(fleet, 1);
                log.info("Starting a " + role + " server in fleet " + fleet.getName());
            } else {
                log.warning("Agones could not allocate a " + role + " server from fleet " + fleet.getName() + ": " + state);
            }
            return Optional.empty();
        }

        if (fleet.isScaleFromZero()) {
            // Agones never removes an Allocated server when a fleet shrinks, so this one stays until it shuts down.
            scale(fleet, 0);
        }
        return Optional.of(answer.path("status").path("gameServerName").asText());
    }

    @Override
    public void start(String role) throws IOException {
        final Fleet fleet = fleet(role);
        // One is starting or Ready already, and in a rollout setting it to one could stop the new version's server
        if (send(request(fleetPath(fleet.getName())).GET().build()).path("spec").path("replicas").asInt() > 0) {
            return;
        }
        scale(fleet, 1);
        log.info("Starting a " + role + " server in fleet " + fleet.getName() + " ahead of time");
    }

    @Override
    public boolean startsOnDemand(String role) throws IOException {
        return fleet(role).isScaleFromZero();
    }

    /** Allocates a Ready server by the unique label it set on itself through the SDK, such as {@code camp-1}. */
    @Override
    public boolean allocateServer(String server) throws IOException {
        final JsonNode found = find(server);
        if (found == null) {
            return false;
        }
        final String state = found.path("status").path("state").asText();
        if ("Allocated".equals(state)) {
            return true;
        }
        if (!"Ready".equals(state)) {
            return false;
        }

        final JsonNode labels = found.path("metadata").path("labels");
        final String label = labels.path("agones.dev/sdk-label").asText("");
        if (label.isBlank()) {
            throw new IOException(server + " has not claimed a server label yet");
        }

        final Map<String, Object> allocation = Map.of(
                "apiVersion", "allocation.agones.dev/v1",
                "kind", "GameServerAllocation",
                "spec", Map.of("selectors", List.of(Map.of(
                        "matchLabels", Map.of("agones.dev/sdk-label", label),
                        "gameServerState", "Ready"))));
        final JsonNode answer = send(request("/apis/allocation.agones.dev/v1/namespaces/" + namespace
                + "/gameserverallocations")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(allocation)))
                .build());

        final String allocated = answer.path("status").path("gameServerName").asText("");
        if (!"Allocated".equals(answer.path("status").path("state").asText()) || !server.equals(allocated)) {
            throw new IOException("Agones allocated '" + allocated + "' when asked for " + server);
        }

        // A scale-from-zero fleet would otherwise start another server to replace the one just taken
        final String fleetName = labels.path("agones.dev/fleet").asText("");
        for (Fleet fleet : fleets.values()) {
            if (fleet.isScaleFromZero() && fleet.getName().equals(fleetName)) {
                scale(fleet, 0);
            }
        }
        return true;
    }

    /**
     * Reads every role fleet, the betterpvp.net/role ones fleet-sync makes, and every proxy fleet Shulker builds from a
     * ProxyFleet, with their sets, servers and caps. Proxies are outdated one at a time, since their players reconnect
     * through the proxies left.
     */
    @Override
    public List<String> outdated() throws IOException {
        final String base = "/apis/agones.dev/v1/namespaces/" + namespace;
        final JsonNode fleetList = send(request(base + "/fleets").GET().build());
        final JsonNode sets = send(request(base + "/gameserversets").GET().build());
        final JsonNode servers = send(request(base + "/gameservers").GET().build());
        final JsonNode autoscalers = listOrEmpty(autoscalers());
        final JsonNode proxyFleets = listOrEmpty(proxyFleets());

        final Map<String, String> current = new HashMap<>();
        final Set<String> proxies = new HashSet<>();
        for (JsonNode fleet : fleetList.path("items")) {
            final JsonNode labels = fleet.path("metadata").path("labels");
            final boolean proxy = labels.has(PROXY_FLEET);
            if (!proxy && !labels.has("betterpvp.net/role")) {
                continue;
            }
            final String name = fleet.path("metadata").path("name").asText();
            final Optional<Fleet> configured = fleets.values().stream()
                    .filter(role -> role.getName().equals(name)).findFirst();
            if (configured.isPresent()) {
                if (configured.get().getUnwantedAfter() != null) {
                    stopUnwanted(configured.get(), fleet);
                }
                if (!configured.get().isReplacedOnRollout()) {
                    continue;
                }
            }
            final JsonNode set = currentSet(fleet, sets.path("items"));
            if (set == null) {
                continue;
            }
            if (proxy) {
                proxies.add(name);
            }
            final String setName = set.path("metadata").path("name").asText();
            final JsonNode status = set.path("status");
            if (status.path("readyReplicas").asInt() + status.path("allocatedReplicas").asInt() > 0) {
                current.put(name, setName);
            }

            final Cap cap = proxy
                    ? proxyCap(named(proxyFleets.path("items"), labels.path(PROXY_FLEET).asText()))
                    : capOf(fleet, autoscalerOf(name, autoscalers.path("items")));
            if (cap == null) {
                continue;
            }
            final int older = allocatedOutside(name, setName, servers.path("items"));
            if (older == 0) {
                endSurge(name, cap);
            } else if (!current.containsKey(name) && fleet.path("spec").path("replicas").asInt() <= older) {
                surge(name, cap, older + 1);
            }
        }
        currentSets = Map.copyOf(current);

        final List<String> outdated = new ArrayList<>();
        final Set<String> proxyPicked = new HashSet<>();
        final List<JsonNode> ordered = new ArrayList<>();
        servers.path("items").forEach(ordered::add);
        ordered.sort(Comparator.comparing(server -> server.path("metadata").path("name").asText()));
        for (JsonNode server : ordered) {
            final String state = server.path("status").path("state").asText();
            if (!("Ready".equals(state) || "Allocated".equals(state)) || !isOutdated(server)) {
                continue;
            }
            final String fleet = server.path("metadata").path("labels").path("agones.dev/fleet").asText("");
            if (proxies.contains(fleet) && !proxyPicked.add(fleet)) {
                continue;
            }
            outdated.add(server.path("metadata").path("name").asText());
        }
        return outdated;
    }

    /** Stops a server that was started for someone who has given up on it since. */
    private void stopUnwanted(Fleet fleet, JsonNode found) throws IOException {
        final String wantedAt = found.path("metadata").path("annotations").path(WANTED_AT).asText("");
        if (!wantedAt.isEmpty() && Instant.parse(wantedAt).isBefore(Instant.now().minus(fleet.getUnwantedAfter()))) {
            // Kubernetes refuses this when someone asked since the fleet was read, and the next check sees that ask
            patch(fleetPath(fleet.getName()), Map.of(
                    "metadata", Map.of("resourceVersion", found.path("metadata").path("resourceVersion").asText(),
                            "annotations", Collections.singletonMap(WANTED_AT, null)),
                    "spec", Map.of("replicas", 0)));
            log.info("Nobody wants the server started in fleet " + fleet.getName() + " any more, stopping it");
        }
    }

    /** Lets the fleet run {@code wanted} servers, so one of the current version starts beside the older ones. */
    private void surge(String fleet, Cap cap, int wanted) throws IOException {
        if (cap.getValue() >= wanted) {
            return;
        }
        final String from = cap.getResource().path("metadata").path("annotations").path(SURGE_FROM).asText("");
        patch(cap.getPath(), Map.of(
                "metadata", Map.of("annotations", Map.of(SURGE_FROM, from.isEmpty() ? String.valueOf(cap.getValue()) : from)),
                "spec", cap.getSpec().apply(wanted)));
        log.info("Letting fleet " + fleet + " run " + wanted + " servers until its older servers stop");
    }

    /** Puts back the cap a surge raised, once no older server is left. */
    private void endSurge(String fleet, Cap cap) throws IOException {
        final String from = cap.getResource().path("metadata").path("annotations").path(SURGE_FROM).asText("");
        if (from.isEmpty()) {
            return;
        }

        final int was = Integer.parseInt(from);
        patch(cap.getPath(), Map.of(
                "metadata", Map.of("annotations", Collections.singletonMap(SURGE_FROM, null)),
                "spec", cap.getSpec().apply(was)));
        log.info("Fleet " + fleet + " is back to " + was + " now that its older servers have stopped");
    }

    /** The autoscaler's most when the fleet has one, and the fleet's own replicas otherwise. */
    private Cap capOf(JsonNode fleet, JsonNode autoscaler) {
        if (autoscaler != null) {
            return new Cap(autoscalers() + "/" + autoscaler.path("metadata").path("name").asText(), autoscaler,
                    autoscaler.path("spec").path("policy").path("buffer").path("maxReplicas").asInt(),
                    most -> Map.of("policy", Map.of("buffer", Map.of("maxReplicas", most))));
        }
        return new Cap("/apis/agones.dev/v1/namespaces/" + namespace + "/fleets/"
                + fleet.path("metadata").path("name").asText(), fleet, fleet.path("spec").path("replicas").asInt(),
                replicas -> Map.of("replicas", replicas));
    }

    /** The ProxyFleet's replicas, since Shulker sets the proxy fleet's from it. */
    private Cap proxyCap(JsonNode proxyFleet) {
        if (proxyFleet == null) {
            return null;
        }
        return new Cap(proxyFleets() + "/" + proxyFleet.path("metadata").path("name").asText(), proxyFleet,
                proxyFleet.path("spec").path("replicas").asInt(), replicas -> Map.of("replicas", replicas));
    }

    private static JsonNode autoscalerOf(String fleet, JsonNode autoscalers) {
        for (JsonNode autoscaler : autoscalers) {
            if (fleet.equals(autoscaler.path("spec").path("fleetName").asText())) {
                return autoscaler;
            }
        }
        return null;
    }

    private static JsonNode named(JsonNode items, String name) {
        for (JsonNode item : items) {
            if (name.equals(item.path("metadata").path("name").asText())) {
                return item;
            }
        }
        return null;
    }

    private static int allocatedOutside(String fleet, String set, JsonNode servers) {
        int count = 0;
        for (JsonNode server : servers) {
            final JsonNode labels = server.path("metadata").path("labels");
            if (fleet.equals(labels.path("agones.dev/fleet").asText())
                    && !set.equals(labels.path("agones.dev/gameserverset").asText())
                    && "Allocated".equals(server.path("status").path("state").asText())) {
                count++;
            }
        }
        return count;
    }

    private String autoscalers() {
        return "/apis/autoscaling.agones.dev/v1/namespaces/" + namespace + "/fleetautoscalers";
    }

    private String proxyFleets() {
        return "/apis/shulkermc.io/v1alpha1/namespaces/" + namespace + "/proxyfleets";
    }

    private String fleetPath(String fleet) {
        return "/apis/agones.dev/v1/namespaces/" + namespace + "/fleets/" + fleet;
    }

    private void patch(String path, Map<String, Object> body) throws IOException {
        send(request(path)
                .header("Content-Type", "application/merge-patch+json")
                .method("PATCH", HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(body)))
                .build());
    }

    private boolean isOutdated(JsonNode server) {
        final JsonNode labels = server.path("metadata").path("labels");
        final String current = currentSets.get(labels.path("agones.dev/fleet").asText(""));
        return current != null && !current.equals(labels.path("agones.dev/gameserverset").asText(""));
    }

    /** The set Agones scales to the fleet: the one whose template is the fleet's, or failing that the newest. */
    private static JsonNode currentSet(JsonNode fleet, JsonNode sets) {
        final String name = fleet.path("metadata").path("name").asText();
        JsonNode newest = null;
        for (JsonNode set : sets) {
            if (!name.equals(set.path("metadata").path("labels").path("agones.dev/fleet").asText())) {
                continue;
            }
            if (set.path("spec").path("template").equals(fleet.path("spec").path("template"))) {
                return set;
            }
            // RFC 3339 timestamps in UTC order as text
            if (newest == null || set.path("metadata").path("creationTimestamp").asText()
                    .compareTo(newest.path("metadata").path("creationTimestamp").asText()) > 0) {
                newest = set;
            }
        }
        return newest;
    }

    /** A list of resources, empty where the cluster does not have their kind. */
    private JsonNode listOrEmpty(String path) throws IOException {
        final HttpRequest request = request(path).GET().build();
        try {
            final HttpResponse<byte[]> response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() == 404) {
                return mapper.createObjectNode();
            }
            if (response.statusCode() / 100 != 2) {
                throw new IOException("Kubernetes answered " + response.statusCode() + " to " + request.uri());
            }
            return mapper.readTree(response.body());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted calling " + request.uri(), interrupted);
        }
    }

    private JsonNode find(String server) throws IOException {
        final HttpRequest request = request("/apis/agones.dev/v1/namespaces/" + namespace + "/gameservers/"
                + URLEncoder.encode(server, StandardCharsets.UTF_8)).GET().build();
        try {
            final HttpResponse<byte[]> response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() == 404) {
                return null;
            }
            if (response.statusCode() / 100 != 2) {
                throw new IOException("Kubernetes answered " + response.statusCode() + " to " + request.uri());
            }
            return mapper.readTree(response.body());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted calling " + request.uri(), interrupted);
        }
    }

    private void scale(Fleet fleet, int replicas) throws IOException {
        final Map<String, Object> body = new HashMap<>(Map.of("spec", Map.of("replicas", replicas)));
        if (fleet.getUnwantedAfter() != null) {
            body.put("metadata", Map.of("annotations",
                    Collections.singletonMap(WANTED_AT, replicas == 0 ? null : Instant.now().toString())));
        }
        patch(fleetPath(fleet.getName()), body);
    }

    private Fleet fleet(String role) throws IOException {
        final Fleet fleet = fleets.get(role);
        if (fleet == null) {
            throw new IOException("No fleet is configured for role " + role);
        }
        return fleet;
    }

    private HttpRequest.Builder request(String path) {
        final HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(apiUrl + path))
                .timeout(Duration.ofSeconds(10));
        final String bearer = token.get();
        if (bearer != null && !bearer.isBlank()) {
            builder.header("Authorization", "Bearer " + bearer.trim());
        }
        return builder;
    }

    private JsonNode send(HttpRequest request) throws IOException {
        try {
            final HttpResponse<byte[]> response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() / 100 != 2) {
                throw new IOException("Kubernetes answered " + response.statusCode() + " to " + request.uri()
                        + ": " + new String(response.body(), StandardCharsets.UTF_8));
            }
            return mapper.readTree(response.body());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted calling " + request.uri(), interrupted);
        }
    }

    /**
     * The Agones fleet a role's servers come from, and the counter that holds their slots. A fleet that scales from
     * zero is started when a server is wanted and none is Ready, and sits at zero otherwise. A rollout replaces the
     * servers of a fleet, unless it is one whose servers are left to finish on the version they started with.
     */
    @Value
    @AllArgsConstructor
    public static class Fleet {
        String name;
        String counter;
        boolean scaleFromZero;
        boolean replacedOnRollout;
        /** How long after the last ask a server that is still starting is stopped again, or null to leave it running. */
        Duration unwantedAfter;

        public Fleet(String name, String counter) {
            this(name, counter, false, true, null);
        }
    }

    /** Where a fleet's size is set, what it is now, and the spec patch that sets it to a given value. */
    @Value
    private static class Cap {
        String path;
        JsonNode resource;
        int value;
        Function<Integer, Map<String, Object>> spec;
    }
}
