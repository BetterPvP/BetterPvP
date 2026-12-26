package me.mykindos.betterpvp.core.world.construction;

import me.mykindos.betterpvp.core.world.schematic.SchematicPlacement;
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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A structure's named points come from the build it shows now, and an upgrade's piece lands on the point named for
 * it, turned the way the structure is.
 */
@DisplayName("Points and upgrade pieces on a structure")
class StructurePointsTest {

    private final StructureCatalogue catalogue = new StructureCatalogue();
    private final SchematicService schematics = mock(SchematicService.class);
    private final World world = mock(World.class);
    private final StructureShapes shapes = new StructureShapes(catalogue, schematics);
    private final Location origin = new Location(world, 0, 0, 0);
    private final Schematic tower = new Schematic(1, 1, 1, List.of());

    @BeforeEach
    void setUp() {
        // Mapper's regions log through Bukkit's logger
        MockBukkit.mock();
        catalogue.register(type());
        final List<CapturedRegion> points = List.of(
                CapturedRegion.capture(new CuboidRegion("upgrade:bell", new Location(world, 0, 0, 0),
                        new Location(world, 1, 1, 1)), origin),
                CapturedRegion.capture(new PointRegion("Upgrade:Bell", new Location(world, 2, 3, 0)), origin),
                CapturedRegion.capture(new PointRegion("door", new Location(world, 1, 0, 0)), origin));
        when(schematics.load("hall")).thenReturn(Optional.of(new Schematic(3, 4, 1, 0, 0, 0, List.of(), points, 0f)));
        when(schematics.load("tower")).thenReturn(Optional.of(tower));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static PlacedStructure hall(int quarterTurns) {
        return new PlacedStructure(UUID.randomUUID(), "hall", new StructurePosition(10, 64, 10, quarterTurns),
                StructureCondition.ACTIVE);
    }

    private static StructureUpgrade upgrade(String id, String piece) {
        return new StructureUpgrade(id, 0, ResourceCost.NONE, Duration.ZERO, piece);
    }

    @Test
    @DisplayName("a point is found by name in any case, skipping an area of the same name")
    void namedPoint() {
        final Location bell = shapes.point(world, hall(0), "upgrade:bell").orElseThrow();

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

    @Test
    @DisplayName("an upgrade's piece lands on its point, turned with the structure")
    void pieceLandsOnItsPoint() {
        final SchematicPlacement piece = shapes.pieceOf(world, hall(1), upgrade("bell", "tower")).orElseThrow();

        assertSame(tower, piece.getSchematic());
        assertEquals(1, piece.getQuarterTurns());
        assertEquals(shapes.point(world, hall(1), "upgrade:bell").orElseThrow().toBlockLocation(), piece.getAnchor());
    }

    @Test
    @DisplayName("an upgrade with no piece, or with no point for it in the build, places nothing")
    void noPiece() {
        assertTrue(shapes.pieceOf(world, hall(0), upgrade("bell", null)).isEmpty());
        assertTrue(shapes.pieceOf(world, hall(0), upgrade("flag", "tower")).isEmpty());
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
