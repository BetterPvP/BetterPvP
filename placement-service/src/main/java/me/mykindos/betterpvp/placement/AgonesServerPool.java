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
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
 * raises the fleet's cap above them by one, the autoscaler's most or the fleet's replicas when it has none, and puts it
 * back once the older servers are gone. The value it raised from is kept in the {@value #SURGE_FROM} annotation.
 */
@Log
public class AgonesServerPool implements ServerPool {

    static final String SURGE_FROM = "betterpvp.net/surge-from";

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

    /** Reads every role fleet, the betterpvp.net/role ones fleet-sync makes, with their sets, servers and autoscalers. */
    @Override
    public List<String> outdated() throws IOException {
        final String base = "/apis/agones.dev/v1/namespaces/" + namespace;
        final JsonNode fleetList = send(request(base + "/fleets?labelSelector="
                + URLEncoder.encode("betterpvp.net/role", StandardCharsets.UTF_8)).GET().build());
        final JsonNode sets = send(request(base + "/gameserversets").GET().build());
        final JsonNode servers = send(request(base + "/gameservers").GET().build());
        final JsonNode autoscalers = send(request(autoscalers()).GET().build());

        final Map<String, String> current = new HashMap<>();
        for (JsonNode fleet : fleetList.path("items")) {
            final String name = fleet.path("metadata").path("name").asText();
            final JsonNode set = currentSet(fleet, sets.path("items"));
            if (set == null) {
                continue;
            }
            final String setName = set.path("metadata").path("name").asText();
            final JsonNode status = set.path("status");
            if (status.path("readyReplicas").asInt() + status.path("allocatedReplicas").asInt() > 0) {
                current.put(name, setName);
            }

            final JsonNode autoscaler = autoscalerOf(name, autoscalers.path("items"));
            final int older = allocatedOutside(name, setName, servers.path("items"));
            if (older == 0) {
                endSurge(fleet, autoscaler);
            } else if (!current.containsKey(name) && fleet.path("spec").path("replicas").asInt() <= older) {
                surge(fleet, autoscaler, older + 1);
            }
        }
        currentSets = Map.copyOf(current);

        final List<String> outdated = new ArrayList<>();
        for (JsonNode server : servers.path("items")) {
            final String state = server.path("status").path("state").asText();
            if (("Ready".equals(state) || "Allocated".equals(state)) && isOutdated(server)) {
                outdated.add(server.path("metadata").path("name").asText());
            }
        }
        return outdated;
    }

    /** Lets the fleet run {@code wanted} servers, so one of the current version starts beside the older ones. */
    private void surge(JsonNode fleet, JsonNode autoscaler, int wanted) throws IOException {
        final String name = fleet.path("metadata").path("name").asText();
        if (autoscaler != null) {
            final int most = autoscaler.path("spec").path("policy").path("buffer").path("maxReplicas").asInt();
            if (most >= wanted) {
                return;
            }
            patch(autoscalers() + "/" + name, surgePatch(autoscaler, most, maxReplicas(wanted)));
        } else {
            patch(fleetPath(name), surgePatch(fleet, fleet.path("spec").path("replicas").asInt(),
                    Map.of("replicas", wanted)));
        }
        log.info("Letting fleet " + name + " run " + wanted + " servers until its older servers stop");
    }

    /** Puts back the cap a surge raised, once no older server is left. */
    private void endSurge(JsonNode fleet, JsonNode autoscaler) throws IOException {
        final String name = fleet.path("metadata").path("name").asText();
        final JsonNode surged = autoscaler != null ? autoscaler : fleet;
        final String from = surged.path("metadata").path("annotations").path(SURGE_FROM).asText("");
        if (from.isEmpty()) {
            return;
        }

        final int was = Integer.parseInt(from);
        final Map<String, Object> metadata = Map.of("annotations", Collections.singletonMap(SURGE_FROM, null));
        if (autoscaler != null) {
            patch(autoscalers() + "/" + name, Map.of("metadata", metadata, "spec", maxReplicas(was)));
        } else {
            patch(fleetPath(name), Map.of("metadata", metadata, "spec", Map.of("replicas", was)));
        }
        log.info("Fleet " + name + " is back to " + was + " now that its older servers have stopped");
    }

    /** Raises a cap, recording what it was unless an earlier surge already did. */
    private static Map<String, Object> surgePatch(JsonNode resource, int was, Map<String, Object> spec) {
        final String from = resource.path("metadata").path("annotations").path(SURGE_FROM).asText("");
        return Map.of("metadata", Map.of("annotations", Map.of(SURGE_FROM, from.isEmpty() ? String.valueOf(was) : from)),
                "spec", spec);
    }

    private static Map<String, Object> maxReplicas(int most) {
        return Map.of("policy", Map.of("buffer", Map.of("maxReplicas", most)));
    }

    private static JsonNode autoscalerOf(String fleet, JsonNode autoscalers) {
        for (JsonNode autoscaler : autoscalers) {
            if (fleet.equals(autoscaler.path("spec").path("fleetName").asText())) {
                return autoscaler;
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
        patch(fleetPath(fleet.getName()), Map.of("spec", Map.of("replicas", replicas)));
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
     * zero is started when a server is wanted and none is Ready, and sits at zero otherwise.
     */
    @Value
    @AllArgsConstructor
    public static class Fleet {
        String name;
        String counter;
        boolean scaleFromZero;

        public Fleet(String name, String counter) {
            this(name, counter, false);
        }
    }
}
