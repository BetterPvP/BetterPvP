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
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** Runs docker/server/assets-tool.sh with a stand-in for curl that notes what it downloaded. */
@EnabledOnOs(value = OS.LINUX, disabledReason = "The script runs in the server image")
@DisplayName("How servers on one machine share the assets tool")
class AssetsToolTest {

    private static final Path SCRIPT = Path.of("../../docker/server/assets-tool.sh").toAbsolutePath().normalize();
    private static final String CURL = """
            #!/usr/bin/env bash
            url="${@: -1}"
            echo "$url" >> "$(dirname "$0")/downloads"
            while [[ $1 != -o ]]; do shift; done
            echo "echo $url" > "$2"
            [[ ! -f $(dirname "$0")/broken ]]
            """;

    @TempDir
    Path folder;
    private Path shared;

    @BeforeEach
    void setUp() throws IOException {
        shared = Files.createDirectory(folder.resolve("shared"));
        Files.writeString(folder.resolve("curl"), CURL).toFile().setExecutable(true);
    }

    @Test
    @DisplayName("only the first server downloads it")
    void downloadedOnce() throws Exception {
        final String first = tool("v1");
        assertEquals("echo https://bucket.s3.region.amazonaws.com/tools/assets/v1/assets\n", Files.readString(Path.of(first)));

        assertEquals(first, tool("v1"));

        assertEquals(1, downloads().size());
    }

    @Test
    @DisplayName("another version is downloaded beside it")
    void otherVersion() throws Exception {
        assertNotEquals(tool("v1"), tool("v2"));
        assertEquals(2, downloads().size());
    }

    @Test
    @DisplayName("a download that fails leaves nothing behind for the next server")
    void failedDownload() throws Exception {
        Files.createFile(folder.resolve("broken"));
        assertEquals("", tool("v1"));
        try (var left = Files.list(shared)) {
            assertEquals(List.of(), left.toList());
        }

        Files.delete(folder.resolve("broken"));
        assertEquals(shared.resolve(".assets-v1").toString(), tool("v1"));
    }

    private String tool(String version) throws Exception {
        final ProcessBuilder script = new ProcessBuilder("bash", SCRIPT.toString(), shared.toString());
        script.environment().putAll(Map.of("PATH", folder + ":" + System.getenv("PATH"), "ASSETS_VERSION", version,
                "ASSETS_BUCKET", "bucket", "ASSETS_REGION", "region",
                "ASSETS_AWS_ACCESS_KEY_ID", "id", "ASSETS_AWS_SECRET_ACCESS_KEY", "secret"));
        final Process run = script.start();
        final String output = new String(run.getInputStream().readAllBytes()).strip();
        run.waitFor();
        return output;
    }

    private List<String> downloads() throws IOException {
        return Files.readAllLines(folder.resolve("downloads"));
    }
}
