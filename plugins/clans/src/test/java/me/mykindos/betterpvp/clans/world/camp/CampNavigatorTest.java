package me.mykindos.betterpvp.clans.world.camp;

import me.mykindos.betterpvp.clans.world.navigation.Navigators;
import me.mykindos.betterpvp.core.world.content.SceneSpawn;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.datapoints.PointRegion;
import me.mykindos.betterpvp.datapoints.Region;
import me.mykindos.betterpvp.datapoints.RegionOptions;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** A camp whose crews land at x 0, with the ship moored at x 20. */
class CampNavigatorTest {

    private final World world = mock(World.class);
    private final Navigators navigators = mock(Navigators.class);
    private final CampNavigator content = new CampNavigator(() -> navigators);
    private final Region landing = new PerspectiveRegion("ship_arrive", new Location(world, 0, 49, 0, 90, -10));
    private final Region berth = new PerspectiveRegion("ship_berth", new Location(world, 20, 50, 0),
            RegionOptions.builder().tags(Set.of("id:berth")).build());

    @Test
    void theNavigatorStandsBetweenTheLandingAndTheShipAndFacesTheLanding() {
        final SceneSpawn navigator = mock(SceneSpawn.class);
        when(navigators.navigator(any(), any())).thenReturn(navigator);

        assertEquals(List.of(navigator), content.sceneObjects(world, RegionIndex.of(world, List.of(landing, berth))));

        final ArgumentCaptor<Location> stand = ArgumentCaptor.forClass(Location.class);
        verify(navigators).navigator(stand.capture(), eq("berth"));
        assertEquals(new Vector(4, 49, 0), stand.getValue().toVector());
        assertEquals(new Vector(-1, 0, 0), stand.getValue().getDirection());
    }

    @Test
    void aMapThatPlacesItsOwnNavigatorKeepsJustThatOne() {
        content.sceneObjects(world, RegionIndex.of(world, List.of(landing, berth,
                new PointRegion("npc_navigator", new Location(world, 2, 49, 5)))));

        verifyNoInteractions(navigators);
    }

    @Test
    void aMapWithoutABerthHasNoNavigator() {
        content.sceneObjects(world, RegionIndex.of(world, List.of(landing)));

        verifyNoInteractions(navigators);
    }
}
