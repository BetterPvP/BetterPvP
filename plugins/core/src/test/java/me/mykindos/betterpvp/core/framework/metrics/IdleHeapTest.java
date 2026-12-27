package me.mykindos.betterpvp.core.framework.metrics;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("The heap an idle server reports, with the Java options servers run with")
class IdleHeapTest {

    private static final Path SERVERS = Path.of("../../deploy/network/templates/servers.yaml");
    private static final Pattern JAVA_OPTS = Pattern.compile("name: JAVA_OPTS\\s+value: (.+)");
    private static final Pattern INTERVAL = Pattern.compile("G1PeriodicGCInterval=\\d+");
    private static final int KEPT_MB = 64;

    @Test
    @Timeout(60)
    @DisplayName("leaves out garbage from its start and still counts what it holds")
    void garbageStopsCounting() throws IOException, InterruptedException {
        final Matcher options = JAVA_OPTS.matcher(Files.readString(SERVERS));
        assertTrue(options.find());
        // Servers wait 30 seconds between collections, which is too long for a test
        final Matcher interval = INTERVAL.matcher(options.group(1));
        assertTrue(interval.find());

        final List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        command.addAll(List.of(interval.replaceAll("G1PeriodicGCInterval=200").split(" ")));
        command.addAll(List.of("-Xmx256m", "-cp", System.getProperty("java.class.path"), IdleHeap.class.getName(),
                Integer.toString(KEPT_MB), "5000"));
        final Process process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        final List<String> lines = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        assertEquals(0, process.waitFor());

        final long started = Long.parseLong(lines.get(0));
        final long idled = Long.parseLong(lines.get(1));
        assertTrue(started >= 2 * KEPT_MB, "reported " + started + " MB with everything held");
        assertTrue(idled < 1.5 * KEPT_MB, "still reports " + idled + " MB");
        assertTrue(idled >= KEPT_MB * 0.9, "reports only " + idled + " MB");
    }
}
