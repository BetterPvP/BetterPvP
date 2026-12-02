package me.mykindos.betterpvp.sessions.service;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The chart keeps rollouts from running two sessions instances side by side. */
class SessionsDeploymentTest {

    private static final Path CHART = Path.of(System.getProperty("repo.root"), "deploy", "network", "templates", "services", "sessions-service.yaml");

    @Test
    void theDeploymentReplacesItsPodInsteadOfRollingIt() throws Exception {
        final List<String> lines = Files.readAllLines(CHART).stream().map(String::strip).toList();
        final int strategy = lines.indexOf("strategy:");
        assertTrue(strategy >= 0, "sessions-service has no strategy, so Kubernetes rolls it");
        assertTrue(lines.size() > strategy + 1 && lines.get(strategy + 1).equals("type: Recreate"),
                "sessions-service must use strategy.type Recreate");
        assertTrue(lines.contains("replicas: 1"));
    }
}
