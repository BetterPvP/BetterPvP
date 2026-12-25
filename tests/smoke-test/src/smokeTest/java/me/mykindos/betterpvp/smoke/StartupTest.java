package me.mykindos.betterpvp.smoke;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Every plugin enables, and what the server registers at startup is held against {@code startup-baseline.properties}.
 * <p>
 * Each BetterPvP plugin's features, listeners and commands, and the items and recipes of each registry, may not drop
 * below the baseline. Dependency-injection errors, reads of tables that are not migrated yet and "already registered"
 * warnings may not rise above it. A pull request that means to drop a count lowers it in the baseline, so the change
 * shows in review.
 */
class StartupTest {

    private static final String SUMMARY = "Startup summary:";
    /** Lines where Guice or Dagger could not build something, or a loader gave up on a class. */
    private static final Pattern DI_ERROR = Pattern.compile("ProvisionException|CreationException|ConfigurationException"
            + "|Guice (provision|configuration|creation) errors|Unable to create injector|Failed to load (command|listener)"
            + "|Error injecting");
    /** Lines where something registered a key that was taken, such as a duplicate recipe. */
    private static final Pattern DUPLICATE = Pattern.compile("already registered|already has a fallback item registered");
    /** Lines where something read a table before the migrations that make it had run. */
    private static final Pattern MISSING_TABLE = Pattern.compile("relation \"[^\"]+\" does not exist");
    /** Keys that may not rise above the baseline. Every other key may not drop below it. */
    private static final Set<String> CEILINGS = Set.of("errors.di", "errors.missing_table", "duplicates");

    private static SmokeServer server;

    @BeforeAll
    static void boot() {
        server = SmokeServer.get();
    }

    @Test
    void everyPluginEnables() {
        final String failure = server.log().stream()
                .filter(line -> line.contains("Error occurred while enabling") || line.contains("Could not load plugin"))
                .findFirst()
                .orElse(null);
        if (failure != null) {
            fail("A plugin failed to start: " + failure.strip());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Core", "Clans", "Champions", "Shops", "Progression", "Golem", "ModelEngine"})
    void pluginEnabled(String plugin) {
        assertTrue(server.log().stream().anyMatch(line -> line.contains("Enabling " + plugin + " v")),
                plugin + " never enabled");
    }

    @Test
    void onlyTheOverworldLoads() {
        assertTrue(server.log().stream().anyMatch(line -> line.contains("minecraft:overworld")),
                "The log names no worlds, so it can't show which ones load");
        assertEquals(List.of(), server.log().stream()
                .filter(line -> line.contains("minecraft:the_nether") || line.contains("minecraft:the_end"))
                .toList());
    }

    @Test
    void startupRegistersNoLessThanTheBaselineAndNoNewErrors() throws Exception {
        server.awaitLog(SUMMARY + " items=", Duration.ofSeconds(60));
        // Tasks scheduled during startup get time to run and log their errors
        Thread.sleep(Duration.ofSeconds(10));
        final List<String> log = server.log();
        final Map<String, Integer> actual = measure(log);
        write(actual);

        final Map<String, Integer> baseline = baseline();
        final List<String> problems = new ArrayList<>();
        final List<String> rises = new ArrayList<>();
        final Set<String> keys = new TreeSet<>(actual.keySet());
        keys.addAll(baseline.keySet());
        for (String key : keys) {
            final Integer expected = baseline.get(key);
            final Integer measured = actual.get(key);
            if (expected == null) {
                problems.add(key + "=" + measured + " is not in the baseline. Add it");
            } else if (measured == null) {
                problems.add(key + " is in the baseline, but the server no longer reports it");
            } else if (CEILINGS.contains(key) && measured > expected) {
                problems.add(key + " rose from " + expected + " to " + measured + ": " + examples(log, key));
            } else if (!CEILINGS.contains(key) && measured < expected) {
                problems.add(key + " dropped from " + expected + " to " + measured
                        + ". If that is intended, lower it in the baseline");
            } else if (!measured.equals(expected)) {
                rises.add(key + " " + expected + " -> " + measured);
            }
        }

        if (!rises.isEmpty()) {
            System.out.println("Startup counts that can be updated in the baseline: " + String.join(", ", rises));
        }
        if (!problems.isEmpty()) {
            fail("Startup differs from smoke-test/startup-baseline.properties:\n  - " + String.join("\n  - ", problems)
                    + "\nWhat this run measured is in smoke-logs/startup-summary.properties");
        }
    }

    /** The counts from the summary lines, and the error and duplicate lines in the whole log. */
    static Map<String, Integer> measure(List<String> log) {
        final Map<String, Integer> counts = new TreeMap<>();
        for (String line : log) {
            final int at = line.indexOf(SUMMARY);
            if (at < 0) {
                continue;
            }
            String prefix = "";
            for (String pair : line.substring(at + SUMMARY.length()).trim().split("\\s+")) {
                final String key = pair.substring(0, pair.indexOf('='));
                final String value = pair.substring(pair.indexOf('=') + 1);
                if (key.equals("plugin")) {
                    prefix = "plugin." + value + ".";
                } else {
                    counts.put(prefix + key, Integer.parseInt(value));
                }
            }
        }
        counts.put("errors.di", (int) log.stream().filter(line -> DI_ERROR.matcher(line).find()).count());
        counts.put("duplicates", (int) log.stream().filter(line -> DUPLICATE.matcher(line).find()).count());
        counts.put("errors.missing_table", (int) log.stream().filter(line -> MISSING_TABLE.matcher(line).find()).count());
        return counts;
    }

    private static String examples(List<String> log, String key) {
        final Pattern pattern = switch (key) {
            case "errors.di" -> DI_ERROR;
            case "errors.missing_table" -> MISSING_TABLE;
            default -> DUPLICATE;
        };
        return log.stream().filter(line -> pattern.matcher(line).find()).limit(3).map(String::strip).toList().toString();
    }

    private static Map<String, Integer> baseline() throws IOException {
        final Path file = Path.of(System.getProperty("smoke.baseline", "startup-baseline.properties"));
        final Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        }
        final Map<String, Integer> baseline = new TreeMap<>();
        properties.stringPropertyNames().forEach(key -> baseline.put(key, Integer.parseInt(properties.getProperty(key).trim())));
        return baseline;
    }

    private static void write(Map<String, Integer> actual) throws IOException {
        final Path dir = Path.of(System.getProperty("smoke.logs", "build/smoke-logs"));
        Files.createDirectories(dir);
        final StringBuilder text = new StringBuilder();
        actual.forEach((key, value) -> text.append(key).append('=').append(value).append('\n'));
        Files.writeString(dir.resolve("startup-summary.properties"), text);
    }
}
