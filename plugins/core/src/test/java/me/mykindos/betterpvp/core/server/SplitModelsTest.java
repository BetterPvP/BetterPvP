package me.mykindos.betterpvp.core.server;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs docker/server/split-models.sh on a server folder the way the entrypoint does, before and after the assets are pulled. */
@DisabledOnOs(value = OS.WINDOWS, disabledReason = "The script needs bash")
@DisplayName("Which models each model plugin loads")
class SplitModelsTest {

    private static final Path SCRIPT = Path.of("../../docker/server/split-models.sh").toAbsolutePath().normalize();
    private static final List<String> ALL = List.of("goblins/Goblin_King.bbmodel", "goblins/old_goblin.bbmodel", "props/generic/rock.bbmodel");

    @TempDir
    Path server;

    @TempDir
    Path logs;

    @Test
    @DisplayName("beside MythicMobs, ModelEngine only loads the models that a mob file names")
    void both() throws Exception {
        write("plugins/ModelEngine-R4.2.0.jar", "");
        write("plugins/MythicMobs-5.14.0.jar", "");
        write("plugins/MythicMobs/mobs/goblins.yml", "King:\n  Skills:\n  - model{mid=goblin_king;n=false} @self ~onSpawn\n  # - model{mid=old_goblin}\n");
        write("plugins/MythicMobs/data/players/saved.yml", "seen: old_goblin\n");
        pull();
        run();
        assertEquals(List.of("goblins/Goblin_King.bbmodel"), models("plugins/ModelEngine/blueprints"));
        assertEquals(ALL, models("plugins/Golem/models"));
    }

    @Test
    @DisplayName("ModelEngine loads the models whose name a mob file only starts")
    void computedName() throws Exception {
        both();
        write("plugins/MythicMobs/mobs/old.yml", "Old:\n  Skills:\n  - model{mid=old_<caster.var.kind>} @self ~onSpawn\n");
        run("--undo");
        run();
        assertEquals(List.of("goblins/Goblin_King.bbmodel", "goblins/old_goblin.bbmodel"), models("plugins/ModelEngine/blueprints"));
    }

    @Test
    @DisplayName("a server without the two loads every model with Golem alone")
    void golemAlone() throws Exception {
        pull();
        run();
        assertEquals(ALL, models("plugins/Golem/models"));
        assertTrue(Files.notExists(server.resolve("plugins/ModelEngine/blueprints")));
    }

    @Test
    @DisplayName("a server that starts again finds every model where the assets are pulled to")
    void startAgain() throws Exception {
        both();
        run("--undo");
        assertEquals(ALL, models("plugins/ModelEngine/blueprints"));
        run();
        assertEquals(List.of("goblins/Goblin_King.bbmodel"), models("plugins/ModelEngine/blueprints"));
        assertEquals(ALL, models("plugins/Golem/models"));
    }

    @Test
    @DisplayName("models that were added or replaced in ModelEngine's folder between two starts stay")
    void changedBetweenStarts() throws Exception {
        both();
        write("plugins/ModelEngine/blueprints/new.bbmodel", "{}");
        Files.delete(server.resolve("plugins/ModelEngine/blueprints/goblins/Goblin_King.bbmodel"));
        write("plugins/ModelEngine/blueprints/goblins/Goblin_King.bbmodel", "newer");
        run("--undo");
        run();
        assertTrue(models("plugins/Golem/models").contains("new.bbmodel"));
        assertEquals("newer", Files.readString(server.resolve("plugins/Golem/models/goblins/Goblin_King.bbmodel")));
    }

    @Test
    @DisplayName("a server without any models starts too")
    void none() throws Exception {
        write("plugins/ModelEngine-R4.2.0.jar", "");
        write("plugins/MythicMobs-5.14.0.jar", "");
        run("--undo");
        run();
        assertEquals(List.of(), models("plugins/Golem/models"));
    }

    private void pull() throws Exception {
        for (String model : ALL) {
            write("plugins/ModelEngine/blueprints/" + model, "{}");
        }
    }

    private void run(String... options) throws Exception {
        final Path log = logs.resolve("log");
        final List<String> command = Stream.of(Stream.of("bash", SCRIPT.toString()), Stream.of(options), Stream.of(server.toString()))
                .flatMap(part -> part).toList();
        final int exit = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start().waitFor();
        assertEquals(0, exit, Files.readString(log));
    }

    private List<String> models(String folder) throws Exception {
        final Path root = server.resolve(folder).toRealPath();
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(Files::isRegularFile).map(file -> root.relativize(file).toString()).sorted().toList();
        }
    }

    private void write(String name, String text) throws Exception {
        final Path file = server.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }
}
