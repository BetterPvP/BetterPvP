package me.mykindos.betterpvp.metrics;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The image lets the heap take a share of the container, and the kernel kills a service whose heap leaves too little. */
class ServiceMemoryTest {

    private static final Path ROOT = Path.of(System.getProperty("repo.root"));

    static List<Path> charts() throws IOException {
        try (Stream<Path> files = Files.list(ROOT.resolve("deploy/network/templates/services"))) {
            return files.filter(file -> Files.exists(ROOT.resolve("services")
                    .resolve(file.getFileName().toString().replace(".yaml", "")))).toList();
        }
    }

    @ParameterizedTest
    @MethodSource("charts")
    void aFullHeapLeavesRoomForTheRestOfJava(Path chart) throws IOException {
        final String yaml = Files.readString(chart);
        assertFalse(yaml.contains("name: JAVA_OPTS"), "JAVA_OPTS in the chart replaces the image's heap limit");

        final long limit = number(yaml, "limits:\\s+memory: (\\d+)Mi");
        final long heap = limit * number(Files.readString(ROOT.resolve("docker/service/Dockerfile")),
                "MaxRAMPercentage=(\\d+)") / 100;
        assertTrue(limit - heap >= 120, "a " + heap + " MB heap leaves " + (limit - heap) + " of " + limit + " MB");
    }

    private static long number(String text, String pattern) {
        final Matcher matcher = Pattern.compile(pattern).matcher(text);
        assertTrue(matcher.find(), "nothing matches " + pattern);
        return Long.parseLong(matcher.group(1));
    }
}
