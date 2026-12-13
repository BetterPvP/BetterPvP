package me.mykindos.betterpvp.core.logging;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A log statement only builds a {@link PendingLog}, which reaches the console and the log database once it is
 * submitted. One that never calls {@code submit()} is dropped without a trace, so every log statement in main code
 * must end in it, or be held in a variable that is submitted later. Reads the source of every plugin, and of the
 * private plugins when they are checked out.
 */
class LogStatementsSubmitTest {

    private static final Pattern STATEMENT = Pattern.compile("\\blog\\.(error|warn|info|debug|trace)\\(");
    private static final Pattern HELD = Pattern.compile("PendingLog\\s+(\\w+)\\s*=\\s*$");

    @Test
    void everyLogStatementIsSubmitted() throws IOException {
        final List<Path> roots = new ArrayList<>(List.of(Path.of("..")));
        final Path privatePlugins = Path.of("../../private");
        if (Files.isDirectory(privatePlugins)) {
            roots.add(privatePlugins);
        }

        final List<String> unsubmitted = new ArrayList<>();
        int scanned = 0;
        for (Path root : roots) {
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file : files.filter(LogStatementsSubmitTest::mainSource).toList()) {
                    final String source = Files.readString(file);
                    if (!source.contains("@CustomLog")) {
                        continue;
                    }
                    scanned++;
                    unsubmitted.addAll(unsubmitted(file, source));
                }
            }
        }

        assertTrue(scanned > 100,
                "the scan found only " + scanned + " logging classes, so it looks in the wrong place");
        assertEquals(List.of(), unsubmitted);
    }

    @Test
    void theCheckFindsAStatementThatIsNotSubmitted() {
        final String source = """
                log.error("dropped", e);
                log.warn("kept {}", name).submit();
                log.info("kept", List.of(a,
                        b)).addContext("k", "v").submit();
                PendingLog held = log.info("kept later");
                held.addContext("k", "v").submit();
                PendingLog forgotten = log.info("dropped too");
                """;

        assertEquals(List.of("Test.java:1", "Test.java:7"), unsubmitted(Path.of("Test.java"), source));
    }

    private static boolean mainSource(Path file) {
        final String path = file.toString().replace('\\', '/');
        return path.endsWith(".java") && path.contains("/src/main/") && !path.contains("/build/")
                && !path.contains("/shelved/");
    }

    // A statement runs to the first ';' outside any parentheses, so chains split over lines are read whole
    private static List<String> unsubmitted(Path file, String source) {
        final List<String> found = new ArrayList<>();
        final Matcher matcher = STATEMENT.matcher(source);
        while (matcher.find()) {
            int depth = 0;
            int end = matcher.end() - 1;
            while (end < source.length()) {
                final char c = source.charAt(end);
                if (c == '(') {
                    depth++;
                } else if (c == ')') {
                    depth--;
                } else if (c == ';' && depth == 0) {
                    break;
                }
                end++;
            }
            if (!source.substring(matcher.start(), end).contains(".submit()")
                    && !submittedLater(source, matcher.start(), end)) {
                final long line = source.substring(0, matcher.start()).chars().filter(c -> c == '\n').count() + 1;
                found.add(file.getFileName() + ":" + line);
            }
        }
        return found;
    }

    // A log held in a PendingLog variable gets more context first and is submitted through that variable later
    private static boolean submittedLater(String source, int start, int end) {
        final int lineStart = source.lastIndexOf('\n', start) + 1;
        final Matcher held = HELD.matcher(source.substring(lineStart, start));
        return held.find() && Pattern.compile("\\b" + held.group(1) + "\\b[^;]*\\.submit\\(\\)")
                .matcher(source.substring(end)).find();
    }
}
