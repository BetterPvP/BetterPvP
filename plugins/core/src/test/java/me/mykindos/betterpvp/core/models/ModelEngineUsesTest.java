package me.mykindos.betterpvp.core.models;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("ModelEngine in Core")
class ModelEngineUsesTest {

    private static final Path COMBAT = Path.of("src/main/java/me/mykindos/betterpvp/core/combat");

    @Test
    @DisplayName("is only used where MythicMobs mobs are hit")
    void onlyForMythicMobs() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            final List<Path> others = files.filter(file -> file.toString().endsWith(".java"))
                    .filter(file -> !file.startsWith(COMBAT.resolve("listeners/mythicmobs")))
                    .filter(file -> !file.equals(COMBAT.resolve("adapters/ModelEngineDamageAdapter.java")))
                    .filter(ModelEngineUsesTest::usesModelEngine)
                    .toList();
            assertEquals(List.of(), others);
        }
    }

    private static boolean usesModelEngine(Path file) {
        try {
            return Files.readString(file).contains("com.ticxo.modelengine");
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
