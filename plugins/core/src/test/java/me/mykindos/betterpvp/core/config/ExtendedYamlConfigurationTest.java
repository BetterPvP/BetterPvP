package me.mykindos.betterpvp.core.config;

import org.bukkit.configuration.ConfigurationSection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The get-or-save reads every typed config uses: a value that is set wins, and a missing one is written with its
 * default so the file gains it.
 */
class ExtendedYamlConfigurationTest {

    @TempDir
    Path folder;

    private final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();

    @Test
    @DisplayName("A missing value is saved with its default, and a set one is read as it is")
    void getOrSaveWritesOnlyMissingValues() {
        config.set("name", "Wolves");
        config.set("size", 4);
        config.set("open", false);

        assertEquals("Wolves", config.getOrSaveString("name", "x"));
        assertEquals(4, config.getOrSaveInt("size", 9));
        assertEquals(false, config.getOrSaveBoolean("open", true));
        assertEquals("tag", config.getOrSaveString("tag", "tag"));
        assertEquals(2, config.getOrSaveInt("level", 2));
        assertEquals(true, config.getOrSaveBoolean("pvp", true));
        assertEquals(List.of(1.5f), config.getOrSaveFloatList("speeds", List.of(1.5f)));

        assertEquals("tag", config.getString("tag"));
        assertEquals(2, config.getInt("level"));
        assertTrue(config.getBoolean("pvp"));
        assertEquals(List.of(1.5f), config.getFloatList("speeds"));
    }

    @Test
    @DisplayName("getOrSaveDouble saves a missing default, reads a set value, and reads a whole number as a double")
    void getOrSaveDouble() {
        config.set("rate", 0.25);
        config.set("whole", 3);
        config.set("word", "fast");

        assertEquals(0.25, config.getOrSaveDouble("rate", 1.0));
        assertEquals(3.0, config.getOrSaveDouble("whole", 1.0));
        assertEquals(1.5, config.getOrSaveDouble("word", 1.5), "a value that isn't a number reads as the default");
        assertEquals(2.5, config.getOrSaveDouble("missing", 2.5));
        assertEquals(2.5, config.getDouble("missing"));
    }

    @Test
    @DisplayName("getOrSaveInt cuts a stored decimal and reads a non-number as the default, as getOrSaveObject does")
    void getOrSaveIntMatchesGetOrSaveObject() {
        config.set("decimal", 4.7);
        config.set("word", "many");

        assertEquals(config.getOrSaveObject("decimal", 9, Integer.class), config.getOrSaveInt("decimal", 9));
        assertEquals(4, config.getOrSaveInt("decimal", 9));
        assertEquals(config.getOrSaveObject("word", 9, Integer.class), config.getOrSaveInt("word", 9));
        assertEquals(9, config.getOrSaveInt("word", 9));
    }

    @Test
    @DisplayName("Only a read that writes a missing default marks the config as needing a save")
    void defaultsWrittenFlag() {
        config.set("size", 4);

        config.getOrSaveInt("size", 9);
        config.getOrSaveDouble("size", 9.0);
        assertFalse(config.hasDefaultsWritten(), "reading set values writes nothing");

        config.getOrSaveDouble("rate", 1.0);
        assertTrue(config.hasDefaultsWritten());

        config.clearDefaultsWritten();
        assertFalse(config.hasDefaultsWritten());
        config.getOrSaveObject("name", "x", String.class);
        assertTrue(config.hasDefaultsWritten());
    }

    @Test
    @DisplayName("A set float list is read from the file")
    void aSetFloatListIsRead() {
        config.set("speeds", List.of(0.5, 2.0));

        assertEquals(List.of(0.5f, 2.0f), config.getOrSaveFloatList("speeds", List.of(1f)));
    }

    @Test
    @DisplayName("getOrSaveObject converts each number type, from a number default or a string one")
    void getOrSaveObjectConvertsNumbers() {
        assertEquals(1.5, config.getOrSaveObject("d", 1.5, Double.class));
        assertEquals(2.5, config.getOrSaveObject("ds", "2.5", Double.class));
        assertEquals(3, config.getOrSaveObject("i", 3, Integer.class));
        assertEquals(4, config.getOrSaveObject("is", "4", Integer.class));
        assertEquals((byte) 5, config.getOrSaveObject("b", (byte) 5, Byte.class));
        assertEquals((byte) 6, config.getOrSaveObject("bs", "6", Byte.class));
        assertEquals(7.5f, config.getOrSaveObject("f", 7.5f, Float.class));
        assertEquals(8.5f, config.getOrSaveObject("fs", "8.5", Float.class));
        assertEquals(9L, config.getOrSaveObject("l", 9L, Long.class));
        assertEquals(10L, config.getOrSaveObject("ls", "10", Long.class));
        assertEquals((short) 11, config.getOrSaveObject("s", (short) 11, Short.class));
        assertEquals((short) 12, config.getOrSaveObject("ss", "12", Short.class));
        assertEquals(List.of("a", "b"), config.getOrSaveObject("list", List.of("a", "b"), List.class));
        assertEquals("text", config.getOrSaveObject("str", "text", String.class));

        assertEquals("2.5", config.getString("ds"), "the default is saved as it was given");
        config.set("i", 30);
        assertEquals(30, config.getOrSaveObject("i", 3, Integer.class));
    }

    @Test
    @DisplayName("A value of another type than asked for falls back to the default")
    void aMismatchedObjectFallsBackToTheDefault() {
        config.set("name", 5);

        assertEquals("fallback", config.getOrSaveObject("name", "fallback", String.class));
    }

    @Test
    @DisplayName("A section is only a section: a plain value at the path isn't one, and getOrCreateSection makes one")
    void sections() {
        config.set("plain", 3);

        assertNull(config.getConfigurationSection("plain"));
        assertNull(config.getConfigurationSection("absent"));
        final ConfigurationSection made = config.getOrCreateSection("shops.market");
        assertSame(made, config.getOrCreateSection("shops.market"));
        assertSame(made, config.getConfigurationSection("shops.market"));
    }

    @Test
    @DisplayName("A file that is missing or isn't valid YAML loads as an empty config")
    void unreadableFilesLoadEmpty() throws IOException {
        final File broken = folder.resolve("broken.yml").toFile();
        Files.writeString(broken.toPath(), "a: [unclosed");

        assertTrue(ExtendedYamlConfiguration.loadConfiguration(folder.resolve("missing.yml").toFile()).getKeys(true).isEmpty());
        assertTrue(ExtendedYamlConfiguration.loadConfiguration(broken).getKeys(true).isEmpty());
    }
}
