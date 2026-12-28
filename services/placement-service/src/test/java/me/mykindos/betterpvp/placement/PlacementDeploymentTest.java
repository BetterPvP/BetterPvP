package me.mykindos.betterpvp.placement;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The chart keeps rollouts from running two Placement pods side by side, and its buckets on every NATS node. */
class PlacementDeploymentTest {

    private static final Path CHART = Path.of(System.getProperty("repo.root"), "deploy", "network", "templates", "services", "placement-service.yaml");
    private static final Path CONFIG = Path.of(System.getProperty("repo.root"), "deploy", "network", "files", "placement-service.toml");
    private static final Path LOCAL = Path.of(System.getProperty("repo.root"), "deploy", "local", "values.yaml");
    private static final Path SITES = Path.of(System.getProperty("repo.root"), "plugins", "core", "src", "main", "resources", "configs", "sites.yml");

    @Test
    void theDeploymentReplacesItsPodInsteadOfRollingIt() throws Exception {
        final List<String> lines = Files.readAllLines(CHART).stream().map(String::strip).toList();
        final int strategy = lines.indexOf("strategy:");
        assertTrue(strategy >= 0, "placement-service has no strategy, so Kubernetes rolls it");
        assertTrue(lines.size() > strategy + 1 && lines.get(strategy + 1).equals("type: Recreate"),
                "placement-service must use strategy.type Recreate");
    }

    @Test
    void theClusterKeepsPlacementsBucketsOnAllThreeNatsNodes() throws Exception {
        final List<String> lines = Files.readAllLines(CONFIG).stream().map(String::strip).toList();
        assertTrue(lines.contains("replicas = 3"), "a bucket on one NATS node stops placement while that node restarts");
    }

    @Test
    void everySiteIsKeptReadyOnTheRolePlacementRunsItOn() throws Exception {
        final Map<String, String> placed = new HashMap<>();
        boolean inSites = false;
        for (String line : Files.readAllLines(CONFIG)) {
            if (line.startsWith("[")) {
                inSites = line.strip().equals("[sites]");
            } else if (inSites && line.contains("=")) {
                final String[] entry = line.replace("\"", "").split("=");
                placed.put(entry[0].strip(), entry[1].strip());
            }
        }

        final Map<String, String> kept = new HashMap<>();
        String site = null;
        for (String line : Files.readAllLines(SITES)) {
            if (line.matches("\\w+:\\s*")) {
                site = line.strip().replace(":", "");
                kept.put(site, "no role");
            } else if (line.startsWith("  role: ")) {
                kept.put(site, line.substring("  role: ".length()).strip());
            }
        }

        assertFalse(kept.isEmpty(), "no sites were read from sites.yml");
        kept.forEach((id, role) -> assertEquals(placed.get(id), role, "the role of site " + id));
    }

    @Test
    void theLocalNetworkCanStartEveryFleetFromNothing() throws Exception {
        assertTrue(Files.readAllLines(LOCAL).contains("onDemand: true"), "deploy/local turns scale_from_zero on with onDemand");
        final Map<String, Boolean> startsFromNothing = new HashMap<>();
        String fleet = null;
        String above = "";
        for (String line : Files.readAllLines(CONFIG)) {
            if (line.startsWith("[")) {
                fleet = line.startsWith("[fleets.") ? line.strip() : null;
                if (fleet != null) {
                    startsFromNothing.put(fleet, false);
                }
            } else if (fleet != null && line.strip().equals("scale_from_zero = true")) {
                startsFromNothing.put(fleet, true);
                final boolean always = fleet.equals("[fleets.event]") || fleet.equals("[fleets.build]");
                assertEquals(!always, above.equals("{{- if .Values.onDemand }}"),
                        fleet + " must start from nothing " + (always ? "everywhere" : "only with onDemand"));
            }
            above = line.strip();
        }

        assertFalse(startsFromNothing.isEmpty(), "no fleets were read from placement-service.toml");
        startsFromNothing.forEach((name, starts) -> assertTrue(starts,
                name + " has no scale_from_zero for onDemand, so deploy/local can never start it"));
    }
}
