package me.mykindos.betterpvp.core.server;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs docker/server/mob-files.sh in a server folder, the way the image's entrypoint does. */
@DisabledOnOs(value = OS.WINDOWS, disabledReason = "The script needs bash")
@DisplayName("Which servers get the image's mob files")
class MobFilesTest {

    private static final Path SCRIPT = Path.of("../../docker/server/mob-files.sh").toAbsolutePath().normalize();

    @TempDir
    Path folder;

    private Path image;
    private Path mythicMobs;

    @BeforeEach
    void imageWithAMob() throws IOException {
        image = folder.resolve("image");
        mythicMobs = folder.resolve("server/plugins/MythicMobs");
        write(image.resolve("Mobs/boss.yml"), "boss:");
        Files.createDirectories(mythicMobs.getParent());
    }

    @Test
    @DisplayName("a server that runs MythicMobs gets them")
    void serverWithMythicMobs() throws Exception {
        installMythicMobs();

        run();

        assertEquals("boss:", Files.readString(mythicMobs.resolve("Mobs/boss.yml")));
    }

    @Test
    @DisplayName("a server without MythicMobs gets none")
    void serverWithoutMythicMobs() throws Exception {
        run();

        assertFalse(Files.exists(mythicMobs));
    }

    @Test
    @DisplayName("a mob file the image no longer has goes, and what the server saved stays")
    void laterStart() throws Exception {
        installMythicMobs();
        write(mythicMobs.resolve("Mobs/removed.yml"), "removed:");
        write(mythicMobs.resolve("data/global-data.json"), "{}");
        write(mythicMobs.resolve("Spawners/arena.yml"), "arena:");

        run();

        assertFalse(Files.exists(mythicMobs.resolve("Mobs/removed.yml")));
        assertTrue(Files.exists(mythicMobs.resolve("Mobs/boss.yml")));
        assertEquals("{}", Files.readString(mythicMobs.resolve("data/global-data.json")));
        assertEquals("arena:", Files.readString(mythicMobs.resolve("Spawners/arena.yml")));
    }

    private void installMythicMobs() throws IOException {
        write(mythicMobs.resolveSibling("MythicMobsPremium-5.14.0-SNAPSHOT.jar"), "");
    }

    private void run() throws IOException, InterruptedException {
        final Path errors = folder.resolve("errors");
        final int exit = new ProcessBuilder("bash", SCRIPT.toString(), image.toString(), folder.resolve("server").toString())
                .redirectError(errors.toFile())
                .start().waitFor();
        assertEquals(0, exit, Files.readString(errors));
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }
}
