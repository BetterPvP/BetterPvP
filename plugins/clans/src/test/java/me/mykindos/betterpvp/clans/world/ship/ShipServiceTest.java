package me.mykindos.betterpvp.clans.world.ship;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSelector;
import me.mykindos.betterpvp.core.world.schematic.SchematicRenderer;
import me.mykindos.betterpvp.core.world.schematic.SchematicService;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.datapoints.Region;
import me.mykindos.betterpvp.datapoints.RegionOptions;
import me.mykindos.betterpvp.structure.Schematic;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.world.WorldUnloadEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Berths in camp worlds, which are filled with a sloop, and in worlds that aren't. */
class ShipServiceTest {

    private final SchematicService schematics = mock(SchematicService.class);
    private final SchematicRenderer renderer = mock(SchematicRenderer.class);
    private final ShipService ships = new ShipService(schematics, renderer, mock(WorldContentService.class), mock(Clans.class));
    private final World camp = world("camps/7");

    @BeforeEach
    void setUp() {
        final Schematic hull = new Schematic(3, 3, 3, List.of());
        when(schematics.load("sloop")).thenReturn(Optional.of(hull));
        when(schematics.load("galleon")).thenReturn(Optional.of(hull));
        final BlockData floor = mock(BlockData.class);
        when(floor.getMaterial()).thenReturn(Material.STONE);
        when(renderer.paste(any())).thenReturn(List.of(new Schematic.PlacedBlock(0, 49, 0, floor)));
        ships.fill(WorldSelector.prefixed("camps/"), "sloop");
    }

    private static World world(String name) {
        final World world = mock(World.class);
        when(world.getName()).thenReturn(name);
        return world;
    }

    private Berth moor(World world, String... tags) {
        final Region marker = new PerspectiveRegion("ship_berth", new Location(world, 0, 49, 0),
                RegionOptions.builder().tags(Set.of(tags)).build());
        ships.contribute(world, List.of(marker));
        return ships.berth(world, "berth").orElseThrow();
    }

    @Test
    void theEmptyBerthOfACampHoldsAShip() {
        final Berth berth = moor(camp, "id:berth");

        assertTrue(berth.isCrewable());
        assertEquals("sloop", berth.getStructure());
    }

    @Test
    void theShipTheMapNamesWins() {
        assertEquals("galleon", moor(camp, "id:berth", "structure:galleon").getStructure());
    }

    @Test
    void anEmptyBerthOutsideACampStaysEmpty() {
        assertFalse(moor(world("oceans/1"), "id:berth").isCrewable());
    }

    @Test
    void aClosedCampLeavesNothingOfItsShipBehind() {
        moor(camp, "id:berth");

        ships.onUnload(new WorldUnloadEvent(camp));

        assertTrue(ships.berths(camp).isEmpty());
        ships.restore(camp);
        verify(renderer, times(1)).restore(eq(camp), anyList());
    }
}
