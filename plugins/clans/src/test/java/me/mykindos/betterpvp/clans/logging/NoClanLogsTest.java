package me.mykindos.betterpvp.clans.logging;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A clan's history is in clan_events now, so no clan change sets a CLAN_* action. Without an action or context the
 * database appender skips a log, and the line still goes to Loki.
 */
class NoClanLogsTest {

    @Test
    void noPluginWritesAClanLog() throws IOException {
        final Path root = Path.of(System.getProperty("repo.root"));
        final List<Path> sources = Stream.of(root.resolve("plugins"), root.resolve("private"))
                .filter(Files::isDirectory)
                .flatMap(NoClanLogsTest::javaSources)
                .filter(source -> source.toString().replace('\\', '/').contains("/src/main/java/"))
                .filter(source -> read(source).contains("setAction(\"CLAN_"))
                .toList();
        assertEquals(List.of(), sources);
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
