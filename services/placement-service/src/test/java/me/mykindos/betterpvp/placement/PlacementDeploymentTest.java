package me.mykindos.betterpvp.placement;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The chart keeps rollouts from running two Placement pods side by side, and its buckets on every NATS node. */
class PlacementDeploymentTest {

    private static final Path CHART = Path.of(System.getProperty("repo.root"), "deploy", "network", "templates", "services", "placement-service.yaml");
    private static final Path CONFIG = Path.of(System.getProperty("repo.root"), "deploy", "network", "files", "placement-service.toml");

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
}
