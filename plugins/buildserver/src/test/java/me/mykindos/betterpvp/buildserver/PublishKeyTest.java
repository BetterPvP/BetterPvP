package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("The key that can write to the asset store")
class PublishKeyTest {

    private static final Path CHARTS = Path.of("../../deploy");
    private static final String SECRET = "assets-publish";

    @Test
    @DisplayName("reaches only the build server")
    void onlyBuildServer() throws IOException {
        final Path servers = CHARTS.resolve("network/templates/servers.yaml");
        try (Stream<Path> files = Files.walk(CHARTS)) {
            assertEquals(List.of(servers), files.filter(file -> file.toString().matches(".*\\.(yaml|tpl)")).filter(PublishKeyTest::namesKey).toList());
        }
        final String chart = Files.readString(servers);
        final int build = chart.indexOf("{{- if eq $role \"build\" }}");
        final int others = chart.indexOf("{{- else }}", build);
        assertTrue(build < chart.indexOf(SECRET));
        assertTrue(chart.lastIndexOf(SECRET) < others);
    }

    private static boolean namesKey(Path file) {
        try {
            return Files.readString(file).contains(SECRET);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
