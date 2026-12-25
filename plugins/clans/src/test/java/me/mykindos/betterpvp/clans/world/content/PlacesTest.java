package me.mykindos.betterpvp.clans.world.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import me.mykindos.betterpvp.clans.world.camp.structure.StartingCamp;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.world.site.ArrivalPoints;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("The places a build can go live as")
class PlacesTest {

    @Test
    @DisplayName("need the datapoints the game looks for")
    void datapoints() {
        final Set<String> names = new HashSet<>();
        for (JsonElement place : JsonParser.parseReader(new InputStreamReader(
                PlacesTest.class.getResourceAsStream("/places.json"), StandardCharsets.UTF_8)).getAsJsonArray()) {
            place.getAsJsonObject().getAsJsonArray("datapoints").forEach(name -> names.add(name.getAsString()));
        }
        assertEquals(Set.of(ArrivalPoints.DEFAULT_MARKER, ShipService.BERTH_POINT, StartingCamp.MARKER), names);
    }
}
