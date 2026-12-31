package me.mykindos.betterpvp.core.world.construction.view;

import me.mykindos.betterpvp.core.world.schematic.SchematicPlacement;
import me.mykindos.betterpvp.structure.Schematic;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Builds stand on flat ground whose top is at y 64, with their low corner at (0, 64, 0). */
@DisplayName("Where hoist towers stand around a build")
class HoistSpotTest {

    private final World world = mock(World.class);
    /** The blocks that differ from the flat ground. */
    private final Map<List<Integer>, Material> changed = new HashMap<>();

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(call -> {
            final int y = call.getArgument(1);
            final Material type = changed.getOrDefault(List.of(call.getArgument(0), y, call.getArgument(2)),
                    y < 64 ? Material.STONE : Material.AIR);
            final Block block = mock(Block.class);
            when(block.getType()).thenReturn(type);
            when(block.isPassable()).thenReturn(type == Material.AIR);
            return block;
        });
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a small house gets one on each side, against the wall and looking at it")
    void small() {
        final List<HoistSpot> spots = HoistSpot.around(box(6, 5, 6));

        assertEquals(Set.of("3.0,-1.0 yaw 0", "7.0,3.0 yaw 90", "3.0,7.0 yaw 180", "-1.0,3.0 yaw 270"),
                spots.stream().map(HoistSpotTest::describe).collect(Collectors.toSet()));
        for (HoistSpot spot : spots) {
            assertEquals(64, spot.getGround());
            assertEquals(64, spot.getBase().getY());
            assertEquals(2, spot.getStoreys(), "six blocks for a five block wall");
        }
    }

    @Test
    @DisplayName("long sides get more of them")
    void large() {
        final List<HoistSpot> spots = HoistSpot.around(box(18, 9, 6));

        assertEquals(8, spots.size());
        assertEquals(3, spots.stream().filter(spot -> spot.getBase().getZ() == -1).count());
        assertEquals(1, spots.stream().filter(spot -> spot.getBase().getX() == -1).count());
    }

    @Test
    @DisplayName("each is as tall as the wall it stands at, and follows a wall that steps back")
    void uneven() {
        final List<Schematic.PlacedBlock> blocks = new ArrayList<>(boxBlocks(6, 9, 4));
        // A low porch in front of the north wall's place, on the far half of the south side
        for (int x = 6; x < 12; x++) {
            for (int z = 0; z < 10; z++) {
                blocks.add(new Schematic.PlacedBlock(x, 0, z, Material.STONE.createBlockData()));
            }
        }
        final List<HoistSpot> south = HoistSpot.around(place(new Schematic(12, 9, 10, blocks))).stream()
                .filter(spot -> spot.getBase().getYaw() == 180).toList();

        assertEquals(List.of("3.0,5.0 yaw 180", "9.0,11.0 yaw 180"), south.stream().map(HoistSpotTest::describe).toList());
        assertEquals(List.of(3, 1), south.stream().map(HoistSpot::getStoreys).toList());
    }

    @Test
    @DisplayName("a block in the way leaves one out, and one overhead keeps it lower")
    void blocked() {
        set(3, 65, -1, Material.OAK_LOG);
        set(3, 71, 7, Material.OAK_LEAVES);

        final List<HoistSpot> spots = HoistSpot.around(box(6, 5, 6));

        assertEquals(3, spots.size());
        assertTrue(spots.stream().noneMatch(spot -> spot.getBase().getZ() == -1));
        assertEquals(1, spots.stream().filter(spot -> spot.getBase().getZ() == 7).findFirst().orElseThrow().getStoreys());
    }

    @Test
    @DisplayName("a chest or a fence on the ground leaves one out, however low it is")
    void furniture() {
        set(3, 64, -1, Material.CHEST);
        set(-1, 64, 2, Material.OAK_FENCE);

        assertEquals(Set.of("7.0,3.0 yaw 90", "3.0,7.0 yaw 180"),
                HoistSpot.around(box(6, 5, 6)).stream().map(HoistSpotTest::describe).collect(Collectors.toSet()));
    }

    @Test
    @DisplayName("something in the way of the crane's arm keeps it lower")
    void arm() {
        set(3, 71, 8, Material.STONE);

        final HoistSpot south = HoistSpot.around(box(6, 5, 6)).stream()
                .filter(spot -> spot.getBase().getZ() == 7).findFirst().orElseThrow();

        assertEquals(1, south.getStoreys());
    }

    @Test
    @DisplayName("its legs start at the lowest ground of a gentle slope, and a cliff leaves it out")
    void slope() {
        set(2, 63, -1, Material.AIR);
        for (int y = 60; y < 64; y++) {
            set(3, y, 7, Material.AIR);
        }

        final List<HoistSpot> spots = HoistSpot.around(box(6, 5, 6));

        assertEquals(3, spots.size());
        final HoistSpot north = spots.stream().filter(spot -> spot.getBase().getZ() == -1).findFirst().orElseThrow();
        assertEquals(63, north.getGround());
        assertEquals(64, north.getBase().getY(), "its body is in the open, so it is lit");
    }

    @Test
    @DisplayName("the load is lifted from the ground on the far side, unless something is in the way")
    void load() {
        set(3, 69, 9, Material.OAK_PLANKS);

        final List<HoistSpot> spots = HoistSpot.around(box(6, 5, 6));

        final Location north = spots.stream().filter(spot -> spot.getBase().getZ() == -1).findFirst().orElseThrow().getLoad();
        assertNotNull(north);
        assertEquals(-3.7, north.getZ(), 1e-6);
        assertEquals(64, north.getY());
        assertNull(spots.stream().filter(spot -> spot.getBase().getZ() == 7).findFirst().orElseThrow().getLoad());
    }

    private void set(int x, int y, int z, @NotNull Material type) {
        changed.put(List.of(x, y, z), type);
    }

    private static @NotNull String describe(@NotNull HoistSpot spot) {
        return spot.getBase().getX() + "," + spot.getBase().getZ() + " yaw " + Math.round(spot.getBase().getYaw());
    }

    private @NotNull SchematicPlacement box(int width, int height, int length) {
        return place(new Schematic(width, height, length, boxBlocks(width, height, length)));
    }

    private @NotNull SchematicPlacement place(@NotNull Schematic schematic) {
        return SchematicPlacement.of(schematic, new Location(world, 0, 64, 0), 0);
    }

    private static @NotNull List<Schematic.PlacedBlock> boxBlocks(int width, int height, int length) {
        final List<Schematic.PlacedBlock> blocks = new ArrayList<>();
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                for (int z = 0; z < length; z++) {
                    blocks.add(new Schematic.PlacedBlock(x, y, z, Material.STONE.createBlockData()));
                }
            }
        }
        return blocks;
    }
}
