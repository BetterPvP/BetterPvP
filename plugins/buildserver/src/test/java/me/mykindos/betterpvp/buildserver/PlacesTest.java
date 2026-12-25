package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("The places a build can go live as")
class PlacesTest {

    @Test
    @DisplayName("each is a world that some server downloads")
    void downloaded() throws IOException {
        final String worlds = Files.readString(Path.of("../../docker/server/worlds.json"));
        final JsonElement places = JsonParser.parseReader(new InputStreamReader(
                PlacesTest.class.getResourceAsStream("/places.json"), StandardCharsets.UTF_8));
        for (JsonElement place : places.getAsJsonArray()) {
            final String world = place.getAsJsonObject().get("world").getAsString();
            assertTrue(worlds.contains('"' + world + '"'), world);
        }
    }
}
