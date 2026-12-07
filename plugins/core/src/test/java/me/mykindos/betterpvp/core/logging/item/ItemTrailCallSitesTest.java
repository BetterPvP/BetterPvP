package me.mykindos.betterpvp.core.logging.item;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Reads the plugins' main sources, so a step nobody records any more, or an ITEM_* log written again, fails here
 * rather than going missing from the trail unnoticed.
 */
class ItemTrailCallSitesTest {

    @Test
    void everyActionIsRecordedSomewhere() {
        final String sources = String.join("\n", mainSources().stream().map(ItemTrailCallSitesTest::read).toList());
        final List<ItemAction> missing = Arrays.stream(ItemAction.values())
                .filter(action -> !Pattern.compile("\\.step\\(ItemAction\\." + action.name() + "\\b").matcher(sources).find())
                .toList();
        assertEquals(List.of(), missing, "no call site records these steps");
    }

    @Test
    void noPluginWritesAnItemLog() {
        // Without an action or context the database appender skips a log, and the line still goes to Loki
        final List<Path> logging = mainSources().stream()
                .filter(source -> read(source).contains("setAction(\"" + ItemAction.PREFIX))
                .toList();
        assertEquals(List.of(), logging);
    }

    private static List<Path> mainSources() {
        final Path root = Path.of(System.getProperty("repo.root"));
        return Stream.of(root.resolve("plugins"), root.resolve("private"))
                .filter(Files::isDirectory)
                .flatMap(ItemTrailCallSitesTest::javaSources)
                .filter(source -> source.toString().replace('\\', '/').contains("/src/main/java/"))
                .toList();
    }

    private static Stream<Path> javaSources(Path folder) {
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(file -> file.toString().endsWith(".java")).toList().stream();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static String read(Path source) {
        try {
            return Files.readString(source);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
