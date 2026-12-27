package me.mykindos.betterpvp.core.world.construction;

import me.mykindos.betterpvp.core.world.schematic.SchematicService;
import me.mykindos.betterpvp.datapoints.CuboidRegion;
import me.mykindos.betterpvp.datapoints.PointRegion;
import me.mykindos.betterpvp.structure.CapturedRegion;
import me.mykindos.betterpvp.structure.Schematic;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A structure's named points come from the build it shows now, turned the way the structure is.
 */
@DisplayName("Points on a structure")
class StructurePointsTest {

    private final StructureCatalogue catalogue = new StructureCatalogue();
    private final SchematicService schematics = mock(SchematicService.class);
    private final World world = mock(World.class);
    private final StructureShapes shapes = new StructureShapes(catalogue, schematics);
    private final Location origin = new Location(world, 0, 0, 0);

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        catalogue.register(type());
        final List<CapturedRegion> points = List.of(
                CapturedRegion.capture(new CuboidRegion("bell", new Location(world, 0, 0, 0),
                        new Location(world, 1, 1, 1)), origin),
                CapturedRegion.capture(new PointRegion("Bell", new Location(world, 2, 3, 0)), origin),
                CapturedRegion.capture(new PointRegion("door", new Location(world, 1, 0, 0)), origin));
        when(schematics.load("hall")).thenReturn(Optional.of(new Schematic(3, 4, 1, 0, 0, 0, List.of(), points, 0f)));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static PlacedStructure hall(int quarterTurns) {
        return new PlacedStructure(UUID.randomUUID(), "hall", new StructurePosition(10, 64, 10, quarterTurns),
                StructureCondition.ACTIVE);
    }

    @Test
    @DisplayName("a point is found by name in any case, skipping an area of the same name")
    void namedPoint() {
        final Location bell = shapes.point(world, hall(0), "bell").orElseThrow();

        assertEquals(12, bell.getBlockX());
        assertEquals(67, bell.getBlockY());
        assertEquals(10, bell.getBlockZ());
        assertTrue(shapes.point(world, hall(0), "chimney").isEmpty());
    }

    @Test
    @DisplayName("a structure of a type nobody registered has no points")
    void unknownType() {
        final PlacedStructure ruin = new PlacedStructure(UUID.randomUUID(), "ruin", new StructurePosition(0, 64, 0, 0),
                StructureCondition.ACTIVE);

        assertTrue(shapes.point(world, ruin, "door").isEmpty());
    }

    private static StructureType type() {
        return new StructureType() {
            @Override
            public @NotNull String getId() {
                return "hall";
            }

            @Override
            public @NotNull Component getDisplayName() {
                return Component.text("Hall");
            }

            @Override
            public int getTier() {
                return 1;
            }

            @Override
            public @NotNull Set<String> getRequiredStructures() {
                return Set.of();
            }

            @Override
            public String getRequiredZoneTag() {
                return null;
            }

            @Override
            public @NotNull List<StructureStage> getStages() {
                return List.of(new StructureStage("hall", ResourceCost.NONE, Duration.ZERO));
            }

            @Override
            public @NotNull StructureFlags getFlags() {
                return StructureFlags.builder().build();
            }
        };
    }
}
