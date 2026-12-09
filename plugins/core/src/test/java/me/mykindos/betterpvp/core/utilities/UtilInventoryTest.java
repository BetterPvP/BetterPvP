package me.mykindos.betterpvp.core.utilities;

import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Counting and taking items from a player by material, by custom item key or by exact stack: the rules costs and
 * recipes rely on.
 */
class UtilInventoryTest {

    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void containsAddsUpEveryStackOfTheMaterial() {
        player.getInventory().setItem(3, new ItemStack(Material.IRON_INGOT, 4));
        player.getInventory().setItem(7, new ItemStack(Material.IRON_INGOT, 3));

        assertTrue(UtilInventory.contains(player, Material.IRON_INGOT, 7));
        assertFalse(UtilInventory.contains(player, Material.IRON_INGOT, 8));
        assertTrue(UtilInventory.contains(player, Material.GOLD_INGOT, 0));
    }

    @Test
    void removingAMaterialTakesFromTheHandsFirst() {
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_INGOT, 2));
        player.getInventory().setItemInOffHand(new ItemStack(Material.IRON_INGOT, 2));
        player.getInventory().setItem(20, new ItemStack(Material.IRON_INGOT, 10));

        assertTrue(UtilInventory.remove(player, Material.IRON_INGOT, 3));

        assertTrue(player.getInventory().getItemInMainHand().isEmpty());
        assertEquals(1, player.getInventory().getItemInOffHand().getAmount());
        assertEquals(10, player.getInventory().getItem(20).getAmount());
    }

    @Test
    void itemsOnlyInTheOffHandCanBeRemoved() {
        player.getInventory().setItemInOffHand(new ItemStack(Material.OAK_SAPLING, 1));

        assertTrue(UtilInventory.contains(player, Material.OAK_SAPLING, 1));
        assertTrue(UtilInventory.remove(player, Material.OAK_SAPLING, 1));

        assertTrue(player.getInventory().getItemInOffHand().isEmpty());
    }

    @Test
    void aRemovalCanTakeFromTheOffHandAndTheInventoryTogether() {
        player.getInventory().setItemInOffHand(new ItemStack(Material.OAK_SAPLING, 2));
        player.getInventory().setItem(20, new ItemStack(Material.OAK_SAPLING, 3));

        assertTrue(UtilInventory.contains(player, Material.OAK_SAPLING, 5));
        assertFalse(UtilInventory.contains(player, Material.OAK_SAPLING, 6));
        assertTrue(UtilInventory.remove(player, Material.OAK_SAPLING, 4));

        assertTrue(player.getInventory().getItemInOffHand().isEmpty());
        assertEquals(1, player.getInventory().getItem(20).getAmount());
    }

    @Test
    void removingAMaterialMovesOnToTheRestOfTheInventory() {
        player.getInventory().setItem(20, new ItemStack(Material.IRON_INGOT, 4));
        player.getInventory().setItem(21, new ItemStack(Material.IRON_INGOT, 4));

        assertTrue(UtilInventory.remove(player, Material.IRON_INGOT, 6));

        assertEquals(2, count(Material.IRON_INGOT));
    }

    @Test
    void removingMoreThanAPlayerHasFailsAndLeavesTheirInventory() {
        player.getInventory().setItem(20, new ItemStack(Material.IRON_INGOT, 4));

        assertFalse(UtilInventory.remove(player, Material.IRON_INGOT, 6));

        assertEquals(4, count(Material.IRON_INGOT));
    }

    @Test
    void aRemovalThatCannotBeMetTakesNothingEvenFromTheHands() {
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_INGOT, 10));
        player.getInventory().setItem(20, new ItemStack(Material.IRON_INGOT, 4));

        assertFalse(UtilInventory.remove(player, Material.IRON_INGOT, 64));

        assertEquals(10, player.getInventory().getItemInMainHand().getAmount());
        assertEquals(14, count(Material.IRON_INGOT));
    }

    @Test
    void aCreativePlayerLosesNothingAndHasEverything() {
        player.setGameMode(GameMode.CREATIVE);
        player.getInventory().setItem(20, new ItemStack(Material.IRON_INGOT, 4));

        assertTrue(UtilInventory.remove(player, Material.IRON_INGOT, 4));
        UtilInventory.remove(player, "betterpvp:coin", 4);

        assertEquals(4, count(Material.IRON_INGOT));
        assertTrue(UtilInventory.contains(player, "betterpvp:coin", 99));
    }

    @Test
    void customItemsAreCountedAndTakenByTheirKeyWhateverTheirCase() {
        player.getInventory().setItem(0, custom(Material.GOLD_NUGGET, "betterpvp:coin", 5));
        player.getInventory().setItem(1, custom(Material.GOLD_NUGGET, "betterpvp:other", 5));
        player.getInventory().setItem(2, new ItemStack(Material.GOLD_NUGGET, 5));
        player.getInventory().setItem(3, custom(Material.GOLD_NUGGET, "BetterPvP:Coin", 3));

        assertTrue(UtilInventory.contains(player, "betterpvp:coin", 8));
        assertFalse(UtilInventory.contains(player, "betterpvp:coin", 9));

        UtilInventory.remove(player, "betterpvp:coin", 6);

        assertEquals(0, player.getInventory().getItem(0) == null ? 0 : player.getInventory().getItem(0).getAmount());
        assertEquals(5, player.getInventory().getItem(1).getAmount());
        assertEquals(5, player.getInventory().getItem(2).getAmount());
        assertEquals(2, player.getInventory().getItem(3).getAmount());
    }

    @Test
    void anExactStackIsTakenOnlyWhenTypeAmountAndMetaAllMatch() {
        player.getInventory().setItem(4, new ItemStack(Material.DIAMOND, 3));

        assertFalse(UtilInventory.remove(player, new ItemStack(Material.DIAMOND, 2)));
        assertFalse(UtilInventory.remove(player, new ItemStack(Material.EMERALD, 3)));
        assertTrue(UtilInventory.remove(player, new ItemStack(Material.DIAMOND, 3)));

        assertEquals(0, count(Material.DIAMOND));
    }

    @Test
    void consumingTheHandTakesOneFromIt() {
        player.getInventory().setItemInMainHand(new ItemStack(Material.BREAD, 2));

        UtilInventory.consumeHand(player);

        assertEquals(1, player.getInventory().getItemInMainHand().getAmount());
    }

    @Test
    void consumingAnEmptyHandDoesNothing() {
        UtilInventory.consumeHand(player);

        assertTrue(player.getInventory().getItemInMainHand().isEmpty());
    }

    @Test
    void countAddsUpTheMatchingStacks() {
        final ItemStack[] contents = {new ItemStack(Material.ARROW, 16), null, new ItemStack(Material.ARROW, 4),
                new ItemStack(Material.STICK, 9)};

        assertEquals(20, UtilInventory.getCount(contents, stack -> stack.getType() == Material.ARROW));
    }

    private static ItemStack custom(Material material, String key, int amount) {
        final ItemStack stack = new ItemStack(material, amount);
        final ItemMeta meta = stack.getItemMeta();
        meta.getPersistentDataContainer().set(CoreNamespaceKeys.CUSTOM_ITEM_KEY, PersistentDataType.STRING, key);
        stack.setItemMeta(meta);
        return stack;
    }

    private int count(Material material) {
        return Arrays.stream(player.getInventory().getContents())
                .filter(stack -> stack != null && stack.getType() == material)
                .mapToInt(ItemStack::getAmount)
                .sum();
    }
}
