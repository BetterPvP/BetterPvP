package me.mykindos.betterpvp.core.server;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Runs docker/server/pull-assets.sh the way a server's entrypoint does. The assets tool is a stand-in that writes one file
 * named after the version and notes what it downloaded.
 */
@EnabledOnOs(value = OS.LINUX, disabledReason = "The script needs flock and GNU cp")
@DisplayName("How servers on one machine share the assets they download")
class PullAssetsTest {

    private static final Path SCRIPT = Path.of("../../docker/server/pull-assets.sh").toAbsolutePath().normalize();
    private static final String TOOL = """
            #!/usr/bin/env bash
            set -euo pipefail
            [[ $1 == pull && $3 == --release ]]
            jq -r '.assets | to_entries[] | "\\(.key) \\(.value.type) \\(.value.version)"' "$4" | while read -r name type version; do
              echo "$name $version" >> "$(dirname "$0")/downloads"
              case $type in
                structure) target=$2/plugins/Core/schematics/$(dirname "$name") ;;
                world) target=$2/worlds/$name ;;
                model) target=$2/plugins/ModelEngine/blueprints/$name ;;
              esac
              mkdir -p "$target"
              echo "$version" > "$target/$(basename "$name")-$version"
              if [[ -f $(dirname "$0")/slow ]]; then sleep 1; fi
              if [[ -f $(dirname "$0")/broken ]]; then exit 1; fi
            done
            """;
    private static final String FIRST = """
            {"assets": {
              "bossworld": {"type": "world", "version": "b1"},
              "templates/islands/ocean": {"type": "world", "version": "o1"},
              "camps/dock": {"type": "structure", "version": "d1"},
              "cannon": {"type": "model", "version": "c1"}
            }}
            """;
    private static final List<String> FIRST_FILES = List.of(
            "plugins/Core/schematics/camps/dock-d1",
            "plugins/Golem/models/cannon/cannon-c1",
            "worlds/bossworld/bossworld-b1",
            "worlds/templates/islands/ocean/ocean-o1");
    private static final List<String> FIRST_DOWNLOADS =
            List.of("bossworld b1", "camps/dock d1", "cannon c1", "templates/islands/ocean o1");

    @TempDir
    Path folder;
    private Path cache;

    @BeforeEach
    void setUp() throws IOException {
        cache = Files.createDirectory(folder.resolve("cache"));
        Files.writeString(folder.resolve("assets"), TOOL).toFile().setExecutable(true);
    }

    @Test
    @DisplayName("a second server gets the same files without a download")
    void secondServerDownloadsNothing() throws Exception {
        assertEquals(0, pull("one", FIRST, cache).waitFor());
        assertEquals(FIRST_DOWNLOADS, downloads());

        assertEquals(0, pull("two", FIRST, cache).waitFor());

        assertEquals(FIRST_FILES, files("one"));
        assertEquals(FIRST_FILES, files("two"));
        assertEquals(FIRST_DOWNLOADS, downloads());
    }

    @Test
    @DisplayName("a new version is downloaded once, and no file of the old one is left")
    void newVersionReplacesTheOldOne() throws Exception {
        pull("one", FIRST, cache).waitFor();
        final String second = FIRST.replace("b1", "b2").replace("d1", "d2");

        assertEquals(0, pull("two", second, cache).waitFor());
        assertEquals(0, pull("three", second, cache).waitFor());

        final List<String> expected = FIRST_FILES.stream()
                .map(file -> file.replace("-b1", "-b2").replace("-d1", "-d2")).toList();
        assertEquals(expected, files("two"));
        assertEquals(expected, files("three"));
        assertEquals(List.of("bossworld b1", "bossworld b2", "camps/dock d1", "camps/dock d2", "cannon c1",
                "templates/islands/ocean o1"), downloads());
        assertEquals(List.of("bossworld-b2"), files("cache/bossworld/files/worlds/bossworld"));
    }

    @Test
    @DisplayName("a server that starts again in the same folder keeps no world or model file of the old version")
    void restartReplacesWorldsAndModels() throws Exception {
        pull("one", FIRST, cache).waitFor();

        assertEquals(0, pull("one", FIRST.replace("b1", "b2").replace("c1", "c2"), cache).waitFor());

        assertEquals(List.of("bossworld-b2"), files("one/worlds/bossworld"));
        assertEquals(List.of("cannon-c2"), files("one/plugins/Golem/models/cannon"));
    }

    @Test
    @DisplayName("a server whose model folder was a link to the assets tool's folder starts with only the current models")
    void linkedModelFolder() throws Exception {
        final Path old = Files.createDirectories(folder.resolve("one/plugins/ModelEngine/blueprints/cannon"));
        Files.createFile(old.resolve("cannon-c0"));
        Files.createSymbolicLink(Files.createDirectories(folder.resolve("one/plugins/Golem")).resolve("models"), old.getParent());

        assertEquals(0, pull("one", FIRST, cache).waitFor());

        assertEquals(FIRST_FILES, files("one"));
    }

    @Test
    @DisplayName("a server without a shared folder that starts again keeps no model file of the old version")
    void restartWithoutACache() throws Exception {
        pull("one", FIRST, Path.of("")).waitFor();

        assertEquals(0, pull("one", FIRST.replace("c1", "c2"), Path.of("")).waitFor());

        assertEquals(List.of("cannon-c2"), files("one/plugins/Golem/models/cannon"));
    }

    @Test
    @DisplayName("a model group in another group's folder stays, whichever the release names first")
    void groupInsideAnotherGroup() throws Exception {
        final String outer = "\"zoo\": {\"type\": \"model\", \"version\": \"z1\"}";
        final String inner = "\"zoo/dogs\": {\"type\": \"model\", \"version\": \"d1\"}";
        final List<String> expected = List.of("dogs/dogs-d1", "zoo-z1");

        for (String release : List.of(outer + "," + inner, inner + "," + outer)) {
            // The second start replaces what the first one left
            assertEquals(0, pull("one", "{\"assets\": {" + release + "}}", cache).waitFor());
            assertEquals(expected, files("one/plugins/Golem/models/zoo"));
        }
    }

    @Test
    @DisplayName("servers that start together download each asset once between them")
    void serversStartingTogether() throws Exception {
        Files.createFile(folder.resolve("slow"));

        final Process one = pull("one", FIRST, cache);
        final Process two = pull("two", FIRST, cache);

        assertEquals(0, one.waitFor());
        assertEquals(0, two.waitFor());
        assertEquals(FIRST_FILES, files("one"));
        assertEquals(FIRST_FILES, files("two"));
        assertEquals(FIRST_DOWNLOADS, downloads());
    }

    @Test
    @DisplayName("a download that was cut off stops the server and is not used by the next one")
    void cutOffDownload() throws Exception {
        final Path broken = Files.createFile(folder.resolve("broken"));
        final String release = "{\"assets\": {\"bossworld\": {\"type\": \"world\", \"version\": \"b1\"}}}";
        assertNotEquals(0, pull("one", release, cache).waitFor());
        assertFalse(Files.exists(cache.resolve("bossworld/version")));

        Files.delete(broken);
        assertEquals(0, pull("two", release, cache).waitFor());

        assertEquals(List.of("worlds/bossworld/bossworld-b1"), files("two"));
        assertEquals("b1", Files.readString(cache.resolve("bossworld/version")).strip());
    }

    @Test
    @DisplayName("an asset the shared folder can't hold is downloaded by the server itself")
    void brokenCacheEntry() throws Exception {
        Files.createFile(cache.resolve("bossworld"));

        assertEquals(0, pull("one", FIRST, cache).waitFor());

        assertEquals(FIRST_FILES, files("one"));
        assertEquals(FIRST_DOWNLOADS, downloads());
    }

    @Test
    @DisplayName("without a shared folder a server downloads everything itself")
    void withoutACache() throws Exception {
        assertEquals(0, pull("one", FIRST, Path.of("")).waitFor());
        assertEquals(0, pull("two", FIRST, folder.resolve("missing")).waitFor());

        assertEquals(FIRST_FILES, files("one"));
        assertEquals(FIRST_FILES, files("two"));
        assertEquals(8, downloads().size());
    }

    private Process pull(String server, String release, Path shared) throws IOException {
        Files.createDirectories(folder.resolve(server));
        return new ProcessBuilder("bash", SCRIPT.toString(), folder.resolve("assets").toString(),
                Files.writeString(folder.resolve(server + ".json"), release).toString(),
                folder.resolve(server).toString(), shared.toString())
                .redirectErrorStream(true)
                .redirectOutput(folder.resolve(server + ".log").toFile())
                .start();
    }

    private List<String> downloads() throws IOException {
        return Files.readAllLines(folder.resolve("downloads")).stream().sorted().toList();
    }

    private List<String> files(String root) throws IOException {
        final Path from = folder.resolve(root);
        try (var paths = Files.walk(from)) {
            return paths.filter(Files::isRegularFile).map(file -> from.relativize(file).toString()).sorted().toList();
        }
    }
}
