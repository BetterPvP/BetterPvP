package me.mykindos.betterpvp.clans.world.camp.storage;

import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.resource.ResourceChests;
import me.mykindos.betterpvp.core.world.construction.ConstructionSite;
import me.mykindos.betterpvp.core.world.construction.ConstructionSites;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.StructureCondition;
import me.mykindos.betterpvp.core.world.construction.StructurePosition;
import me.mykindos.betterpvp.core.world.construction.StructureShapes;
import me.mykindos.betterpvp.core.world.construction.Worksite;
import me.mykindos.betterpvp.core.world.content.WorldContentScope;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.core.world.schematic.SchematicPlacement;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.structure.Schematic;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A Storehouse with a resource chest at x 0 and an ordinary chest at x 1, and one stone in its lockbox. */
@DisplayName("Handing back what a lockbox holds")
class LockboxReturnTest {

    private static final SiteKey CAMP = Camps.keyFor(7);
    private static final byte[] BYTES = {1, 2, 3};
    private static final String ENCODED = Base64.getEncoder().encodeToString(BYTES);

    private final Camp camp = new Camp();
    private final PlacedStructure storehouse = new PlacedStructure(UUID.randomUUID(), "storehouse",
            new StructurePosition(0, 64, 0, 0), StructureCondition.ACTIVE);
    private final CampStore store = mock(CampStore.class);
    private final World world = mock(World.class);
    private final Inventory resourceChest = mock(Inventory.class);
    private final Inventory chest = mock(Inventory.class);
    private final ItemStack stone = mock(ItemStack.class);
    private MockedStatic<ItemStack> items;
    private LockboxReturn lockboxes;

    @BeforeEach
    void setUp() {
        when(stone.getType()).thenReturn(Material.STONE);
        when(stone.serializeAsBytes()).thenReturn(BYTES);
        items = Mockito.mockStatic(ItemStack.class);
        items.when(() -> ItemStack.deserializeBytes(any())).thenReturn(stone);

        camp.getHolding().getStructures().add(storehouse);
        camp.getLockboxes().put(storehouse.getId(), Arrays.asList(ENCODED, null));
        when(store.cached(7)).thenReturn(Optional.of(camp));
        final ConstructionSites sites = mock(ConstructionSites.class);
        when(sites.worksite(world)).thenReturn(Optional.of(
                new Worksite(CAMP, mock(ConstructionSite.class), camp.getHolding(), world)));

        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        final Block resourceBlock = chestBlock(0, resourceChest);
        final Block chestBlock = chestBlock(1, chest);
        when(world.getBlockAt(0, 64, 0)).thenReturn(resourceBlock);
        when(world.getBlockAt(1, 64, 0)).thenReturn(chestBlock);
        final BlockData data = mock(BlockData.class);
        when(data.getMaterial()).thenReturn(Material.CHEST);
        when(data.clone()).thenReturn(data);
        final Schematic build = new Schematic(2, 1, 1, List.of(new Schematic.PlacedBlock(0, 0, 0, data),
                new Schematic.PlacedBlock(1, 0, 0, data)));
        final StructureShapes shapes = mock(StructureShapes.class);
        when(shapes.placementOf(world, storehouse)).thenReturn(Optional.of(
                SchematicPlacement.of(build, new Location(world, 0, 64, 0), 0)));
        final ResourceChests resourceChests = mock(ResourceChests.class);
        when(resourceChests.chests(camp.getHolding(), world)).thenReturn(List.of(new CampChest(storehouse, 0, 64, 0)));
        lockboxes = new LockboxReturn(store, sites, shapes, resourceChests);
    }

    @AfterEach
    void tearDown() {
        items.close();
    }

    @Test
    @DisplayName("its items go into the ordinary chests and their record, and never into a resource chest")
    void fillsTheChests() {
        when(chest.addItem(any(ItemStack[].class))).thenReturn(new HashMap<>());
        when(chest.getContents()).thenReturn(new ItemStack[]{stone});

        open();

        verify(chest).addItem(stone);
        verify(resourceChest, never()).addItem(any(ItemStack[].class));
        assertEquals(Map.of("1,0,0", List.of(ENCODED)), storehouse.getStorage());
        assertTrue(camp.getLockboxes().isEmpty());
        verify(store).changed(7);
    }

    @Test
    @DisplayName("what does not fit stays saved, and drops when the Storehouse is demolished")
    void keepsWhatDoesNotFit() {
        when(chest.addItem(any(ItemStack[].class))).thenReturn(new HashMap<>(Map.of(0, stone)));
        when(chest.getContents()).thenReturn(new ItemStack[0]);

        open();

        assertEquals(Map.of(storehouse.getId(), List.of(ENCODED)), camp.getLockboxes());
        verify(world, never()).dropItemNaturally(any(), any(ItemStack.class));

        final Location at = new Location(world, 0, 64, 0);
        lockboxes.drop(CAMP, storehouse, at);

        verify(world).dropItemNaturally(at, stone);
        assertNull(camp.getLockboxes().get(storehouse.getId()));
    }

    private void open() {
        lockboxes.install(world, mock(RegionIndex.class), mock(WorldContentScope.class));
    }

    private static Block chestBlock(int x, Inventory inventory) {
        final Block block = mock(Block.class);
        final Chest state = mock(Chest.class);
        when(block.getX()).thenReturn(x);
        when(block.getY()).thenReturn(64);
        when(block.getType()).thenReturn(Material.CHEST);
        when(block.getState(false)).thenReturn(state);
        when(state.getBlockInventory()).thenReturn(inventory);
        return block;
    }
}
