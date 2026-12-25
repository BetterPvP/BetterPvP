package me.mykindos.betterpvp.core.server;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs docker/server/used-models.sh on a server folder the way the entrypoint does once it has its worlds and structures. */
@DisabledOnOs(value = OS.WINDOWS, disabledReason = "The script needs bash and jq")
@DisplayName("Which models a server downloads for its worlds and structures")
class UsedModelsTest {

    private static final Path SCRIPT = Path.of("../../docker/server/used-models.sh").toAbsolutePath().normalize();

    @TempDir
    Path folder;

    @Test
    @DisplayName("a server gets the models that are placed in its worlds and structures and that its role doesn't load")
    void usedModels() throws Exception {
        write("server/worlds/templates/camp/placed-models.json", "[\"props/street\", \"cannon\"]");
        write("server/worlds/spawn/placed-models.json", "[]");
        write("server/plugins/Core/schematics/camps/barracks_1.placed-models.json", "[\"props/old\", \"gone\", \"spawn\"]");
        assertEquals(Set.of("props/street", "props/old"), run());
        assertTrue(Files.readString(folder.resolve("errors")).contains("not published: gone, spawn"));
    }

    @Test
    @DisplayName("a server without placed models gets none")
    void noModels() throws Exception {
        assertEquals(Set.of(), run());
        assertEquals("", Files.readString(folder.resolve("errors")));
    }

    private Set<String> run() throws Exception {
        final Path release = write("release.json", """
                {"assets": {"spawn": {"type": "world"}, "cannon": {"type": "model"}, "props/street": {"type": "model"},
                  "props/old": {"type": "model"}, "unused": {"type": "model"}}}""");
        final Path role = write("role.json", "{\"assets\": {\"spawn\": {\"type\": \"world\"}, \"cannon\": {\"type\": \"model\"}}}");
        final Path output = folder.resolve("output");
        final int exit = new ProcessBuilder("bash", SCRIPT.toString(), release.toString(), role.toString(), folder.resolve("server").toString())
                .redirectOutput(output.toFile())
                .redirectError(folder.resolve("errors").toFile())
                .start().waitFor();
        assertEquals(0, exit, Files.readString(folder.resolve("errors")));
        return JsonParser.parseString(Files.readString(output)).getAsJsonObject().getAsJsonObject("assets").keySet();
    }

    private Path write(String name, String text) throws Exception {
        final Path file = folder.resolve(name);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, text);
    }
}
