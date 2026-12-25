package me.mykindos.betterpvp.core.server;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import lombok.Value;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs docker/server/role-assets.sh, which picks the build assets a server downloads, the way its entrypoint does. */
@DisabledOnOs(value = OS.WINDOWS, disabledReason = "The script needs bash and jq")
@DisplayName("Which build assets a server downloads")
class RoleAssetsTest {

    private static final Path IMAGE = Path.of("../../docker/server").toAbsolutePath().normalize();
    private static final String RELEASE = """
            {"assets": {
              "spawn": {"type": "world"},
              "bossworld": {"type": "world"},
              "dungeons/braewood_caverns": {"type": "world"},
              "dungeons/braewood_citadel": {"type": "world"},
              "dungeons/duskmire_pinnacle": {"type": "world"},
              "dungeons/oakmist_valley": {"type": "world"},
              "templates/camp": {"type": "world"},
              "templates/islands/fishing": {"type": "world"},
              "templates/islands/mining": {"type": "world"},
              "templates/islands/ocean": {"type": "world"},
              "templates/islands/woodcutting": {"type": "world"},
              "unlisted": {"type": "world"},
              "camps/dock": {"type": "structure"},
              "altar": {"type": "model"},
              "cannon": {"type": "model"}
            }}
            """;
    private static final String MODELS = """
            {"shared": ["cannon"], "dungeon": ["altar"]}
            """;

    @TempDir
    Path folder;

    @ParameterizedTest
    @CsvSource({
            "spawn, spawn templates/islands/ocean",
            "resource, templates/islands/fishing templates/islands/mining templates/islands/ocean templates/islands/woodcutting",
            "camp, templates/camp templates/islands/ocean",
            "dungeon, dungeons/braewood_caverns dungeons/braewood_citadel dungeons/duskmire_pinnacle dungeons/oakmist_valley",
            "event, bossworld",
            "all, spawn templates/camp templates/islands/fishing templates/islands/mining templates/islands/ocean "
                    + "templates/islands/woodcutting unlisted bossworld dungeons/braewood_caverns "
                    + "dungeons/braewood_citadel dungeons/duskmire_pinnacle dungeons/oakmist_valley"
    })
    @DisplayName("a role gets the worlds listed for it, and role all gets every world")
    void worldsOfARole(String role, String worlds) throws Exception {
        assertEquals(Set.of(worlds.split(" ")), assets(run(role, IMAGE.resolve("worlds.json")), "world"));
    }

    @Test
    @DisplayName("the build server downloads no worlds")
    void buildServerHasNoWorlds() throws Exception {
        assertEquals(Set.of(), assets(run("build", IMAGE.resolve("worlds.json")), "world"));
    }

    @Test
    @DisplayName("a role gets every structure, and the shared models beside its own")
    void structuresAndModels() throws Exception {
        final Result camp = run("camp", IMAGE.resolve("worlds.json"));

        assertEquals(Set.of("camps/dock"), assets(camp, "structure"));
        assertEquals(Set.of("cannon"), assets(camp, "model"));
        assertEquals(Set.of("altar", "cannon"), assets(run("dungeon", IMAGE.resolve("worlds.json")), "model"));
    }

    @Test
    @DisplayName("the build server gets every model, since builders can place any of them")
    void buildServerHasEveryModel() throws Exception {
        assertEquals(Set.of("altar", "cannon"), assets(run("build", IMAGE.resolve("worlds.json")), "model"));
    }

    @Test
    @DisplayName("a role with an empty list gets no worlds, and a role without a list is refused")
    void emptyAndMissingLists() throws Exception {
        final Path worlds = write("worlds.json", "{\"build\": []}");

        assertEquals(Set.of(), assets(run("build", worlds), "world"));
        final Result missing = run("spawn", worlds);
        assertNotEquals(0, missing.exit);
        assertTrue(missing.errors.contains("worlds.json has no list for role spawn"), missing.errors);
    }

    @Test
    @DisplayName("the check fails on a listed world that is not published, and names published worlds no role loads")
    void checkNamesUnpublishedWorlds() throws Exception {
        final Result published = run("--check", IMAGE.resolve("worlds.json"));
        assertEquals(0, published.exit, published.errors);
        assertEquals("Worlds no role loads: unlisted", published.output.strip());

        final Result unpublished = run("--check", write("worlds.json", "{\"spawn\": [\"spawn\", \"harbour\"]}"));
        assertNotEquals(0, unpublished.exit);
        assertTrue(unpublished.errors.contains("worlds.json lists worlds that are not published: harbour"), unpublished.errors);
    }

    @Test
    @DisplayName("a role that runs a site copied from a template downloads that template")
    void sitesHaveTheirTemplates() throws Exception {
        final YamlConfiguration sites = YamlConfiguration.loadConfiguration(new File("src/main/resources/configs/sites.yml"));
        final JsonObject worlds = JsonParser.parseString(Files.readString(IMAGE.resolve("worlds.json"))).getAsJsonObject();

        for (String site : sites.getKeys(false)) {
            final ConfigurationSection world = sites.getConfigurationSection(site + ".world");
            final String template = world.getString("clone", world.getString("from"));
            if (template != null) {
                final String role = sites.getString(site + ".role");
                assertTrue(worlds.getAsJsonArray(role).toString().contains('"' + template + '"'),
                        "worlds.json does not list " + template + " for " + role + ", which runs " + site);
            }
        }
    }

    private Result run(String mode, Path worlds) throws IOException, InterruptedException {
        final Path output = folder.resolve("output");
        final Path errors = folder.resolve("errors");
        final int exit = new ProcessBuilder("bash", IMAGE.resolve("role-assets.sh").toString(), mode,
                write("models.json", MODELS).toString(), worlds.toString())
                .redirectInput(write("release.json", RELEASE).toFile())
                .redirectOutput(output.toFile())
                .redirectError(errors.toFile())
                .start().waitFor();
        return new Result(exit, Files.readString(output), Files.readString(errors));
    }

    private Path write(String name, String text) throws IOException {
        return Files.writeString(folder.resolve(name), text);
    }

    private static Set<String> assets(Result result, String type) {
        assertEquals(0, result.exit, result.errors);
        final JsonObject assets = JsonParser.parseString(result.output).getAsJsonObject().getAsJsonObject("assets");
        assets.entrySet().removeIf(asset -> !asset.getValue().getAsJsonObject().get("type").getAsString().equals(type));
        return assets.keySet();
    }

    @Value
    private static class Result {
        int exit;
        String output;
        String errors;
    }
}
