package me.mykindos.betterpvp.core.utilities;

import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which items count as which kind of gear, whether an item fits a player's inventory and where the rest goes, the
 * undroppable flag, and the format item lists are saved in.
 */
class UtilItemTest {

    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void gearIsToldApartByItsMaterial() {
        assertTrue(UtilItem.isSword(new ItemStack(Material.IRON_SWORD)));
        assertTrue(UtilItem.isAxe(new ItemStack(Material.IRON_AXE)));
        assertFalse(UtilItem.isAxe(new ItemStack(Material.IRON_PICKAXE)), "a pickaxe is not an axe");
        assertTrue(UtilItem.isPickaxe(Material.DIAMOND_PICKAXE));
        assertTrue(UtilItem.isShovel(Material.STONE_SHOVEL));
        assertTrue(UtilItem.isHoe(Material.GOLDEN_HOE));
        assertTrue(UtilItem.isRanged(new ItemStack(Material.CROSSBOW)));
        assertTrue(UtilItem.isArmour(Material.CHAINMAIL_LEGGINGS));
        assertFalse(UtilItem.isArmour(Material.IRON_INGOT));
    }

    @Test
    void weaponsAreSwordsAxesAndRangedAndToolsAreTheRest() {
        assertTrue(UtilItem.isWeapon(new ItemStack(Material.BOW)));
        assertTrue(UtilItem.isWeapon(new ItemStack(Material.WOODEN_AXE)));
        assertFalse(UtilItem.isWeapon(new ItemStack(Material.IRON_PICKAXE)));
        assertTrue(UtilItem.isTool(new ItemStack(Material.IRON_PICKAXE)));
        assertTrue(UtilItem.isTool(new ItemStack(Material.WOODEN_AXE)), "an axe is both");
        assertFalse(UtilItem.isTool(new ItemStack(Material.IRON_SWORD)));
    }

    @Test
    void twoEmptyStacksAreSimilarAndOtherwiseTheStacksMustMatch() {
        assertTrue(UtilItem.isSimilar(new ItemStack(Material.AIR), new ItemStack(Material.AIR)));
        assertTrue(UtilItem.isSimilar(new ItemStack(Material.STONE, 3), new ItemStack(Material.STONE, 9)));
        assertFalse(UtilItem.isSimilar(new ItemStack(Material.STONE), new ItemStack(Material.DIRT)));
    }

    @Test
    void anItemFitsAnEmptySlotOrAStackWithRoom() {
        assertTrue(UtilItem.fits(player, new ItemStack(Material.STONE), 1));

        fill(Material.DIRT);
        player.getInventory().setItem(0, new ItemStack(Material.STONE, 60));

        assertTrue(UtilItem.fits(player, new ItemStack(Material.STONE), 4));
        assertFalse(UtilItem.fits(player, new ItemStack(Material.STONE), 5));
        assertFalse(UtilItem.fits(player, new ItemStack(Material.GRAVEL), 1));
        assertFalse(UtilItem.fits(player, new ItemStack(Material.STONE), 0));
    }

    @Test
    void whatDoesNotFitIsDroppedAtThePlayersFeet() {
        fill(Material.DIRT);

        UtilItem.insert(player, new ItemStack(Material.DIAMOND, 2));

        final List<Item> dropped = player.getWorld().getEntitiesByClass(Item.class).stream().toList();
        assertEquals(1, dropped.size());
        assertEquals(new ItemStack(Material.DIAMOND, 2), dropped.getFirst().getItemStack());
    }

    @Test
    void anItemThatFitsGoesStraightIn() {
        UtilItem.insert(player, new ItemStack(Material.DIAMOND, 2));
        UtilItem.insert(player, new ItemStack(Material.AIR));

        assertTrue(player.getInventory().contains(Material.DIAMOND, 2));
        assertTrue(player.getWorld().getEntitiesByClass(Item.class).isEmpty());
    }

    @Test
    void anUndroppableCopyIsMarkedAndTheOriginalIsNot() {
        final ItemStack original = new ItemStack(Material.IRON_SWORD);

        final ItemStack marked = UtilItem.makeUndroppable(original);

        assertTrue(UtilItem.isUndroppable(marked));
        assertFalse(UtilItem.isUndroppable(original));
    }

    @Test
    void aListOfItemsComesBackAsItWasSavedGapsIncluded() {
        final ArrayList<ItemStack> items = new ArrayList<>(Arrays.asList(new ItemStack(Material.DIAMOND, 3), null,
                new ItemStack(Material.IRON_SWORD)));

        final ArrayList<ItemStack> restored = UtilItem.deserializeItemStackList(UtilItem.serializeItemStackList(items));

        assertEquals(items, restored);
    }

    @Test
    void aMapOfSlotsToItemsComesBackAsItWasSaved() {
        final Map<Integer, ItemStack> slots = new HashMap<>();
        slots.put(4, new ItemStack(Material.GOLD_INGOT, 7));
        slots.put(9, null);

        final Map<Integer, ItemStack> restored = UtilItem.deserializeItemStackMap(UtilItem.serializeItemStackMap(slots));

        assertEquals(new ItemStack(Material.GOLD_INGOT, 7), restored.get(4));
        assertTrue(restored.containsKey(9));
        assertNull(restored.get(9));
    }

    // Every slot, armour and off hand included, as MockBukkit looks for an empty slot across all of them
    private void fill(Material material) {
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(material, 64));
        }
    }
}
