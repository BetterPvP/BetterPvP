package me.mykindos.betterpvp.placement;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Placement's config file: written from the bundled one on first start, and every setting falls back to a default. */
class PlacementConfigTest {

    @TempDir
    Path folder;

    @Test
    void aMissingConfigIsWrittenFromTheBundledOneAndRead() throws IOException {
        final Path path = folder.resolve("config.toml");

        final PlacementConfig config = PlacementConfig.load(path);

        assertTrue(Files.exists(path));
        assertEquals("bpvp", config.getPrefix());
        assertEquals(Duration.ofSeconds(60), config.getLeaseTtl());
        assertEquals("resource", config.roleOf("mining"));
        assertEquals(new AgonesServerPool.Fleet("camp", "camp-slots", false, true, null), config.getFleets().get("camp"));
        assertTrue(config.getFleets().get("event").isScaleFromZero());
        assertEquals(new AgonesServerPool.Fleet("build", "players", true, false, Duration.ofMinutes(5)), config.getFleets().get("build"));
        assertEquals(new ReportedServerLoads.Thresholds(0.75, 0.9, 40, 50, Duration.ofSeconds(30)), config.getFull());
    }

    @Test
    void anExistingConfigIsNotOverwritten() throws IOException {
        final Path path = folder.resolve("config.toml");
        Files.writeString(path, "prefix = \"staging\"\n");

        assertEquals("staging", PlacementConfig.load(path).getPrefix());
        assertEquals("prefix = \"staging\"\n", Files.readString(path));
    }

    @Test
    void anEmptyConfigFallsBackToEveryDefault() throws IOException {
        final Path path = folder.resolve("config.toml");
        Files.writeString(path, "");

        final PlacementConfig config = PlacementConfig.load(path);

        assertEquals("nats://127.0.0.1:4222", config.getNatsUrl());
        assertEquals("", config.getNatsToken());
        assertEquals(3, config.getReplicas());
        assertEquals("camp", config.getDefaultRole());
        assertTrue(config.getSites().isEmpty());
        assertTrue(config.getFleets().isEmpty());
        assertEquals("network", config.getRealm());
        assertEquals("camp", config.getCampSite());
        assertEquals("spawn", config.getSpawnSite());
        assertEquals("https://kubernetes.default.svc", config.getKubernetesUrl());
        assertEquals("", config.getNamespace());
        assertEquals("/var/run/secrets/kubernetes.io/serviceaccount/token", config.getTokenFile());
        assertEquals("/var/run/secrets/kubernetes.io/serviceaccount/ca.crt", config.getCaFile());
    }

    @Test
    void aSiteWithoutARoleRunsOnTheDefaultRole() throws IOException {
        final Path path = folder.resolve("config.toml");
        Files.writeString(path, "default_role = \"spawn\"\n[sites]\ndungeon = \"dungeon\"\n");

        final PlacementConfig config = PlacementConfig.load(path);

        assertEquals("dungeon", config.roleOf("dungeon"));
        assertEquals("spawn", config.roleOf("anything-else"));
    }

    @Test
    void aFleetWithoutNamesTakesItsRoleAndASlotsCounter() throws IOException {
        final Path path = folder.resolve("config.toml");
        Files.writeString(path, "[fleets.dungeon]\n");

        assertEquals(Map.of("dungeon", new AgonesServerPool.Fleet("dungeon", "dungeon-slots", false, true, null)),
                PlacementConfig.load(path).getFleets());
    }

    @Test
    void customThresholdsAreRead() throws IOException {
        final Path path = folder.resolve("config.toml");
        Files.writeString(path, "[full]\nsoft_heap = 0.5\nhard_heap = 0.6\nsoft_mspt = 30.0\nhard_mspt = 45.0\n"
                + "report_ttl_seconds = 10\n");

        assertEquals(new ReportedServerLoads.Thresholds(0.5, 0.6, 30, 45, Duration.ofSeconds(10)),
                PlacementConfig.load(path).getFull());
    }

    @Test
    void invalidTomlIsRefused() throws IOException {
        final Path path = folder.resolve("config.toml");
        Files.writeString(path, "prefix = \n[[[");

        final IOException error = assertThrows(IOException.class, () -> PlacementConfig.load(path));
        assertTrue(error.getMessage().startsWith("Invalid TOML in"));
        assertFalse(error.getMessage().isBlank());
    }

}
