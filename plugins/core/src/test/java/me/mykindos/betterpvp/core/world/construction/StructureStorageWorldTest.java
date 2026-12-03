package me.mykindos.betterpvp.core.world.construction;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Container;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The containers of a placed build, read and changed in a real world. */
@DisplayName("A build's containers in the world")
class StructureStorageWorldTest {

    private ServerMock server;
    private WorldMock world;
    private final StructureStorage.Slot chest = new StructureStorage.Slot("1,0,0", 0, 1, 64, 0);
    private final StructureStorage.Slot stone = new StructureStorage.Slot("0,0,0", 0, 0, 64, 0);
    private final StructureStorage.Slot far = new StructureStorage.Slot("2,0,0", 0, 5000, 64, 5000);

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("camp");
        world.loadChunk(0, 0);
        world.getBlockAt(1, 64, 0).setType(Material.CHEST);
        world.getBlockAt(0, 64, 0).setType(Material.STONE);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private Inventory chestInventory() {
        return ((Container) world.getBlockAt(1, 64, 0).getState(false)).getInventory();
    }

    private static PlacedStructure structure(Map<String, List<String>> storage) {
        final PlacedStructure structure = new PlacedStructure(UUID.randomUUID(), "store",
                new StructurePosition(0, 64, 0, 0), StructureCondition.ACTIVE);
        structure.setStorage(storage);
        return structure;
    }

    @Test
    @DisplayName("emptying a container clears it, so taking it out of the world drops nothing")
    void empties() {
        chestInventory().addItem(new ItemStack(Material.DIAMOND, 3));

        StructureStorage.empty(world, chest);

        assertTrue(Arrays.stream(chestInventory().getContents()).allMatch(Objects::isNull));
    }

    @Test
    @DisplayName("closing a container closes it for everyone looking in")
    void closes() {
        final PlayerMock looking = server.addPlayer();
        looking.openInventory(chestInventory());
        assertEquals(1, chestInventory().getViewers().size());

        StructureStorage.close(world, chest);

        assertTrue(chestInventory().getViewers().isEmpty());
    }

    @Test
    @DisplayName("capturing an empty container forgets what the record held for it, and forgets the record once empty")
    void capturesEmpty() {
        final Map<String, List<String>> storage = new HashMap<>();
        storage.put("1,0,0", List.of("old"));
        final PlacedStructure structure = structure(storage);

        assertTrue(StructureStorage.capture(world, structure, chest));

        assertNull(structure.getStorage());
    }

    @Test
    @DisplayName("a block that isn't a container, or one in an unloaded chunk, can't be captured and is left alone")
    void onlyLoadedContainers() {
        final PlacedStructure structure = structure(Map.of("0,0,0", List.of("old")));

        assertFalse(StructureStorage.capture(world, structure, stone));
        assertFalse(StructureStorage.capture(world, structure, far));
        StructureStorage.empty(world, far);
        StructureStorage.close(world, stone);
        StructureStorage.restore(world, structure, stone);

        assertEquals(Map.of("0,0,0", List.of("old")), structure.getStorage());
        assertEquals(Material.STONE, world.getBlockAt(0, 64, 0).getType());
    }

    @Test
    @DisplayName("with nothing recorded, restoring, settling and dropping change nothing")
    void nothingRecorded() {
        final PlacedStructure structure = structure(null);
        chestInventory().addItem(new ItemStack(Material.DIAMOND));

        StructureStorage.restore(world, structure, chest);
        assertFalse(StructureStorage.settle(world, structure, List.of(chest), new Location(world, 0, 65, 0)));
        StructureStorage.drop(structure, new Location(world, 0, 65, 0));

        assertEquals(Material.DIAMOND, chestInventory().getItem(0).getType());
        assertTrue(world.getEntities().isEmpty());
    }

    @Test
    @DisplayName("a record whose containers all remain settles without moving anything, and a drop needs a world")
    void settledAlready() {
        final PlacedStructure structure = structure(Map.of("1,0,0", List.of()));

        assertFalse(StructureStorage.settle(world, structure, List.of(chest), new Location(world, 0, 65, 0)));
        StructureStorage.drop(structure, new Location(null, 0, 65, 0));

        assertEquals(Map.of("1,0,0", List.of()), structure.getStorage());
    }
}
