package me.mykindos.betterpvp.clans.clans.map;

import me.mykindos.betterpvp.core.map.PointOfInterest;
import me.mykindos.betterpvp.core.map.events.MapPointOfInterestEvent;
import me.mykindos.betterpvp.core.utilities.WorldDatapoints;
import me.mykindos.betterpvp.datapoints.PointRegion;
import me.mykindos.betterpvp.datapoints.RegionOptions;
import org.bukkit.Location;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

@DisplayName("Map icons from datapoints")
class MapIconProviderTest {

    private final MapIconProvider provider = new MapIconProvider();
    private MockedStatic<WorldDatapoints> datapoints;

    @BeforeEach
    void setUp() {
        MockBukkit.mock().addSimpleWorld("spawn");
        datapoints = mockStatic(WorldDatapoints.class);
    }

    @AfterEach
    void tearDown() {
        datapoints.close();
        MockBukkit.unmock();
    }

    private void saved(String name) {
        datapoints.when(() -> WorldDatapoints.readRegions(any())).thenReturn(Optional.of(List.of(
                new PointRegion("map_icon", new Location(null, 1, 2, 3), RegionOptions.builder().tags(Set.of("icon:player", "caption:" + name)).build()),
                new PointRegion("dock", new Location(null, 1, 2, 3)))));
    }

    private List<String> shown() {
        final MapPointOfInterestEvent event = new MapPointOfInterestEvent();
        provider.onPointsOfInterest(event);
        return event.getPointsOfInterest().stream().map(PointOfInterest::getName).toList();
    }

    @Test
    @DisplayName("stay until the plugin reloads, and then show what is saved")
    void reload() {
        saved("Harbour");
        assertEquals(List.of("Harbour"), shown());
        saved("Market");
        assertEquals(List.of("Harbour"), shown());
        provider.reload();
        assertEquals(List.of("Market"), shown());
    }
}
