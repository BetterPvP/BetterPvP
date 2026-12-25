package me.mykindos.betterpvp.placement;

import lombok.Value;
import me.mykindos.betterpvp.network.protocol.Subjects;
import org.tomlj.Toml;
import org.tomlj.TomlParseResult;
import org.tomlj.TomlTable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/** Placement's {@code config.toml}. */
@Value
public class PlacementConfig {

    String natsUrl;
    String natsToken;
    String prefix;
    int replicas;
    Duration leaseTtl;

    /** The role a site runs on when {@link #sites} does not name one. */
    String defaultRole;
    Map<String, String> sites;
    Map<String, AgonesServerPool.Fleet> fleets;
    ReportedServerLoads.Thresholds full;

    /** The realm name the servers are given, whose newest season decides which clan a joining player is in. */
    String realm;
    String campSite;
    String spawnSite;

    String kubernetesUrl;
    /** Empty means the namespace the service account lives in. */
    String namespace;
    String tokenFile;
    String caFile;

    public String roleOf(String siteId) {
        return sites.getOrDefault(siteId, defaultRole);
    }

    /** Writes the bundled config to {@code path} first when nothing is there. */
    public static PlacementConfig load(Path path) throws IOException {
        if (Files.notExists(path)) {
            try (InputStream bundled = PlacementConfig.class.getResourceAsStream("/config.toml")) {
                if (bundled == null) {
                    throw new IOException("The bundled config.toml is missing");
                }
                Files.copy(bundled, path);
            }
        }
        final TomlParseResult toml = Toml.parse(path);
        if (toml.hasErrors()) {
            throw new IOException("Invalid TOML in " + path + ": " + toml.errors());
        }
        return from(toml);
    }

    private static PlacementConfig from(TomlParseResult toml) {
        final Map<String, String> sites = new HashMap<>();
        final TomlTable siteTable = toml.getTable("sites");
        if (siteTable != null) {
            siteTable.keySet().forEach(site -> sites.put(site, siteTable.getString(site)));
        }

        final Map<String, AgonesServerPool.Fleet> fleets = new HashMap<>();
        final TomlTable fleetTable = toml.getTable("fleets");
        if (fleetTable != null) {
            for (String role : fleetTable.keySet()) {
                final TomlTable fleet = fleetTable.getTable(role);
                if (fleet != null) {
                    final Long unwantedAfter = fleet.getLong("unwanted_after_seconds");
                    fleets.put(role, new AgonesServerPool.Fleet(fleet.getString("fleet", () -> role),
                            fleet.getString("counter", () -> role + "-slots"),
                            fleet.getBoolean("scale_from_zero", () -> false),
                            fleet.getBoolean("replace_on_rollout", () -> true),
                            unwantedAfter == null ? null : Duration.ofSeconds(unwantedAfter)));
                }
            }
        }

        return new PlacementConfig(
                toml.getString("nats_url", () -> "nats://127.0.0.1:4222"),
                toml.getString("nats_token", () -> ""),
                toml.getString("prefix", () -> Subjects.DEFAULT_PREFIX),
                Math.toIntExact(toml.getLong("replicas", () -> 3L)),
                Duration.ofSeconds(toml.getLong("lease_ttl_seconds", () -> 60L)),
                toml.getString("default_role", () -> "camp"),
                Map.copyOf(sites),
                Map.copyOf(fleets),
                new ReportedServerLoads.Thresholds(
                        toml.getDouble("full.soft_heap", () -> 0.75),
                        toml.getDouble("full.hard_heap", () -> 0.9),
                        toml.getDouble("full.soft_mspt", () -> 40),
                        toml.getDouble("full.hard_mspt", () -> 50),
                        Duration.ofSeconds(toml.getLong("full.report_ttl_seconds", () -> 30L))),
                toml.getString("realm", () -> "network"),
                toml.getString("camp_site", () -> "camp"),
                toml.getString("spawn_site", () -> "spawn"),
                toml.getString("kubernetes_url", () -> "https://kubernetes.default.svc"),
                toml.getString("namespace", () -> ""),
                toml.getString("token_file", () -> "/var/run/secrets/kubernetes.io/serviceaccount/token"),
                toml.getString("ca_file", () -> "/var/run/secrets/kubernetes.io/serviceaccount/ca.crt"));
    }
}
