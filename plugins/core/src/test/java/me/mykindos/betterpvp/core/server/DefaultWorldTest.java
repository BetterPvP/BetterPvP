package me.mykindos.betterpvp.core.server;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs docker/server/default-world.sh in a server folder, the way the image's entrypoint does. */
@DisabledOnOs(value = OS.WINDOWS, disabledReason = "The script needs bash and jq")
@DisplayName("The world a server starts on")
class DefaultWorldTest {

    private static final Path IMAGE = Path.of("../../docker/server").toAbsolutePath().normalize();

    private static final String VOID_SPAWN = "worlds/void/dimensions/minecraft/overworld/data/paper/level_overrides.dat";

    @TempDir
    Path folder;

    @ParameterizedTest
    @CsvSource({"spawn, spawn", "resource, void", "camp, void", "dungeon, void", "event, bossworld", "all, world",
            "build, world"})
    @DisplayName("each role starts on its own world, and only the all-in-one and build servers on 'world'")
    void worldOfARole(String role, String world) throws Exception {
        Files.writeString(folder.resolve("server.properties"), "level-name=world\nmotd=Hello");

        assertEquals(0, run(role), errors());

        final Properties properties = properties();
        assertEquals(world, properties.getProperty("level-name"));
        assertEquals("Hello", properties.getProperty("motd"));
        assertEquals(world.equals("void") ? "minecraft:flat" : null, properties.getProperty("level-type"));
    }

    @Test
    @DisplayName("every role that has a list of worlds has a world to start on")
    void everyRoleHasOne() throws Exception {
        final JsonObject worlds = JsonParser.parseString(Files.readString(IMAGE.resolve("worlds.json"))).getAsJsonObject();
        for (String role : worlds.keySet()) {
            assertEquals(0, run(role), errors());
        }
    }

    @Test
    @DisplayName("a role without a world is refused")
    void unknownRole() throws Exception {
        assertNotEquals(0, run("harbour"));
        assertTrue(errors().contains("default-worlds.json has no world for role harbour"), errors());
    }

    @Test
    @DisplayName("a map in the older layout keeps its data points and minimap where the converted map is")
    void olderLayout() throws Exception {
        write("worlds/spawn/region/r.0.0.mca");
        write("worlds/spawn/level.dat");
        write("worlds/spawn/dataPoints.json");
        write("worlds/spawn/data/bpvp_map.dat");
        write("worlds/spawn/data/raids.dat");
        write("worlds/spawn/dimensions/minecraft/overworld/stale.json");

        write("worlds/spawn/dimensions/minecraft/sites/other/level.dat");

        // The second run is a start after one that was stopped before Paper had converted the map
        assertEquals(0, run("spawn"), errors());
        assertEquals(0, run("spawn"), errors());

        assertTrue(exists("worlds/spawn/dimensions/minecraft/overworld/dataPoints.json"));
        assertTrue(exists("worlds/spawn/dimensions/minecraft/overworld/data/bpvp_map.dat"));
        assertTrue(exists("worlds/spawn/dimensions/minecraft/sites/other/level.dat"));
        assertTrue(exists("worlds/spawn/region/r.0.0.mca"));
        assertTrue(exists("worlds/spawn/level.dat"));
        assertTrue(exists("worlds/spawn/data/raids.dat"));
        assertFalse(exists("worlds/spawn/dimensions/minecraft/overworld/stale.json"));
    }

    @Test
    @DisplayName("a map in the current layout is left as it is")
    void currentLayout() throws Exception {
        write("worlds/spawn/level.dat");
        write("worlds/spawn/dimensions/minecraft/overworld/region/r.0.0.mca");
        write("worlds/spawn/dimensions/minecraft/overworld/dataPoints.json");

        assertEquals(0, run("spawn"), errors());

        assertTrue(exists("worlds/spawn/level.dat"));
        assertTrue(exists("worlds/spawn/dimensions/minecraft/overworld/region/r.0.0.mca"));
        assertTrue(exists("worlds/spawn/dimensions/minecraft/overworld/dataPoints.json"));
    }

    @Test
    @DisplayName("a published map's datapacks are left out, and those of the all-in-one server's own world stay")
    void datapacks() throws Exception {
        write("worlds/bossworld/level.dat");
        write("worlds/bossworld/region/r.0.0.mca");
        write("worlds/bossworld/datapacks/old/pack.mcmeta");
        write("worlds/spawn/datapacks/old/pack.mcmeta");
        write("worlds/world/datapacks/own/pack.mcmeta");

        assertEquals(0, run("event"), errors());
        assertEquals(0, run("spawn"), errors());
        assertEquals(0, run("all"), errors());

        assertFalse(exists("worlds/bossworld/datapacks"));
        assertTrue(exists("worlds/bossworld/level.dat"));
        assertTrue(exists("worlds/bossworld/region/r.0.0.mca"));
        assertFalse(exists("worlds/spawn/datapacks"));
        assertTrue(exists("worlds/world/datapacks/own/pack.mcmeta"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"camp", "resource", "dungeon"})
    @DisplayName("a new empty world comes with its spawn and nothing else, so its seed is its own")
    void emptyWorldHasItsSpawn(String role) throws Exception {
        assertEquals(0, run(role), errors());

        try (Stream<Path> files = Files.walk(folder.resolve("worlds"))) {
            assertEquals(List.of(folder.resolve(VOID_SPAWN)), files.filter(Files::isRegularFile).toList());
        }
        assertArrayEquals(Files.readAllBytes(IMAGE.resolve("void-spawn.dat")), Files.readAllBytes(folder.resolve(VOID_SPAWN)));
    }

    @Test
    @DisplayName("an empty world that is already there keeps the spawn it has")
    void emptyWorldIsKept() throws Exception {
        write(VOID_SPAWN);

        assertEquals(0, run("camp"), errors());

        assertEquals("content", Files.readString(folder.resolve(VOID_SPAWN)));
    }

    private int run(String role) throws IOException, InterruptedException {
        return new ProcessBuilder("bash", IMAGE.resolve("default-world.sh").toString(), role,
                IMAGE.resolve("default-worlds.json").toString())
                .directory(folder.toFile())
                .redirectOutput(folder.resolve("output").toFile())
                .redirectError(folder.resolve("errors").toFile())
                .start().waitFor();
    }

    private String errors() throws IOException {
        return Files.readString(folder.resolve("errors"));
    }

    private Properties properties() throws IOException {
        final Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(folder.resolve("server.properties"))) {
            properties.load(in);
        }
        return properties;
    }

    private void write(String path) throws IOException {
        final Path file = folder.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "content");
    }

    private boolean exists(String path) {
        return Files.exists(folder.resolve(path));
    }
}
