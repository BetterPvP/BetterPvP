package me.mykindos.betterpvp.core.world.schematic;

import me.mykindos.betterpvp.structure.Schematic;
import me.mykindos.betterpvp.structure.SchematicFormat;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Saving writes a schematic in the format its name asks for, or as a structure, and makes the next load read it
 * fresh. A file no format can read, or one that fails to read or write, gives nothing back.
 */
@DisplayName("Saving and reloading schematics")
class SchematicServiceSaveTest {

    @TempDir
    File folder;

    private SchematicService service;

    /** Writes a schematic as its width, and reads one back of that width. */
    private static final class WidthFormat implements SchematicFormat {
        private final String extension;

        private WidthFormat(String extension) {
            this.extension = extension;
        }

        @Override
        public @NotNull String id() {
            return extension;
        }

        @Override
        public @NotNull Set<String> extensions() {
            return Set.of(extension);
        }

        @Override
        public @NotNull Schematic read(@NotNull InputStream in) throws IOException {
            final int width = Integer.parseInt(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            return new Schematic(width, 1, 1, List.of());
        }

        @Override
        public void write(@NotNull OutputStream out, @NotNull Schematic schematic) throws IOException {
            out.write(String.valueOf(schematic.getWidth()).getBytes(StandardCharsets.UTF_8));
        }
    }

    /** Reads only, and fails on every read. */
    private static final class BrokenFormat implements SchematicFormat {
        @Override
        public @NotNull String id() {
            return "broken";
        }

        @Override
        public @NotNull Set<String> extensions() {
            return Set.of("broken");
        }

        @Override
        public @NotNull Schematic read(@NotNull InputStream in) throws IOException {
            throw new IOException("corrupt");
        }
    }

    @BeforeEach
    void setUp() {
        service = new SchematicService(folder);
        service.register(new WidthFormat("structure"));
        service.register(new WidthFormat("wide"));
        service.register(new BrokenFormat());
    }

    private static Schematic ofWidth(int width) {
        return new Schematic(width, 1, 1, List.of());
    }

    @Test
    @DisplayName("a name without a known extension is saved as a structure, and loads back by its name")
    void savesAsAStructure() throws IOException {
        final File file = service.save("hut", ofWidth(4)).orElseThrow();

        assertEquals(new File(folder, "hut.structure"), file);
        assertEquals("4", Files.readString(file.toPath()));
        assertEquals(4, service.load("hut").orElseThrow().getWidth());
    }

    @Test
    @DisplayName("an extension picks the format, and a nested name gets its folders made")
    void extensionPicksTheFormat() throws IOException {
        final File file = service.save("camp/tower.wide", ofWidth(9)).orElseThrow();

        assertEquals(new File(new File(folder, "camp"), "tower.wide"), file);
        assertEquals("9", Files.readString(file.toPath()));
        assertEquals(9, service.load("camp/tower").orElseThrow().getWidth());
    }

    @Test
    @DisplayName("saving over a loaded schematic drops the cached copy and counts a new generation")
    void savingOverReloads() {
        service.save("hut", ofWidth(2));
        final Schematic before = service.load("hut").orElseThrow();
        final long generation = service.generation();

        service.save("hut", ofWidth(5));

        assertEquals(generation + 1, service.generation());
        final Schematic after = service.load("hut").orElseThrow();
        assertNotSame(before, after);
        assertEquals(5, after.getWidth());
    }

    @Test
    @DisplayName("clearing the cache makes the next load read the file again")
    void clearingTheCache() throws IOException {
        service.save("hut", ofWidth(2));
        final Schematic before = service.load("hut").orElseThrow();
        assertSame(before, service.load("hut").orElseThrow());
        Files.writeString(new File(folder, "hut.structure").toPath(), "7");
        final long generation = service.generation();

        service.clearCache();

        assertEquals(generation + 1, service.generation());
        assertEquals(7, service.load("hut").orElseThrow().getWidth());
    }

    @Test
    @DisplayName("a format that only reads can't save, and nothing loads from the attempt")
    void readOnlyFormatCantSave() {
        assertTrue(service.save("old.broken", ofWidth(3)).isEmpty());
        assertTrue(service.load("old").isEmpty());
    }

    @Test
    @DisplayName("a file that fails to read, or that no format reads, loads as nothing")
    void unreadableFiles() throws IOException {
        Files.writeString(new File(folder, "ruin.broken").toPath(), "x");
        Files.writeString(new File(folder, "notes.txt").toPath(), "x");

        assertTrue(service.load("ruin").isEmpty());
        assertTrue(service.load("notes.txt").isEmpty());
    }

    @Test
    @DisplayName("a folder in the way of a nested save means nothing is saved")
    void blockedFolder() throws IOException {
        Files.writeString(new File(folder, "camp").toPath(), "a file, not a folder");

        assertTrue(service.save("camp/tower", ofWidth(1)).isEmpty());
    }

    @Test
    @DisplayName("a name with only an extension's dot and nothing after has no format")
    void trailingDot() {
        assertEquals(Optional.empty(), service.formatFor("hut."));
    }
}
