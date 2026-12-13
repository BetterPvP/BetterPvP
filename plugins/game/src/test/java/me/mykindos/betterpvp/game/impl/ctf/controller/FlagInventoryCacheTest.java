package me.mykindos.betterpvp.game.impl.ctf.controller;

import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.model.setting.hotbar.HotBarLayoutManager;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The hotbar a flag carrier gives up: swapped out for the flag on pickup, and handed back exactly as it was, empty slots
 * included, on the drop.
 */
@DisplayName("A flag carrier's hotbar")
class FlagInventoryCacheTest {

    private final HotBarLayoutManager layouts = mock(HotBarLayoutManager.class);
    private final ItemFactory items = mock(ItemFactory.class);
    private ServerMock server;
    private PlayerMock player;
    private FlagInventoryCache cache;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The placeholder item reads its material's default attributes, which MockBukkit leaves unimplemented
        MockBukkitGaps.fillDefaultAttributeModifiers();
        player = server.addPlayer();
        cache = new FlagInventoryCache(mock(GamePlugin.class), layouts, mock(ItemRegistry.class), items);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("is swapped for the flag and handed back as it was, empty slots included")
    void swappedAndHandedBack() {
        player.getInventory().setItem(0, new ItemStack(Material.IRON_SWORD));
        player.getInventory().setItem(4, new ItemStack(Material.BOW));
        final ItemStack banner = new ItemStack(Material.RED_BANNER);

        cache.setInventory(player, everySlot(banner));

        assertTrue(cache.hasCache(player));
        for (int slot = 0; slot < 9; slot++) {
            assertEquals(banner, player.getInventory().getItem(slot));
        }

        cache.refundInventory(player);

        assertFalse(cache.hasCache(player));
        assertEquals(Material.IRON_SWORD, player.getInventory().getItem(0).getType());
        assertEquals(Material.BOW, player.getInventory().getItem(4).getType());
        assertNull(player.getInventory().getItem(1));
    }

    @Test
    @DisplayName("an empty placeholder slot comes back as the item the player's layout puts there")
    void placeholdersComeBackAsTheLayoutItem() {
        final ItemStack placeholder = new ItemStack(Material.STICK);
        player.getInventory().setItem(2, placeholder);
        when(items.isItemOfType(argThat(item -> item.getType() == Material.STICK), any())).thenReturn(true);
        when(layouts.getPlayerHotBarLayoutSlot(player, 2)).thenReturn(new ItemStack(Material.DIAMOND_AXE));

        cache.setInventory(player, everySlot(new ItemStack(Material.RED_BANNER)));
        cache.refundInventory(player);

        assertEquals(Material.DIAMOND_AXE, player.getInventory().getItem(2).getType());
    }

    @Test
    @DisplayName("a player with nothing held back gets nothing on a refund")
    void nothingHeldBackNothingRefunded() {
        player.getInventory().setItem(0, new ItemStack(Material.IRON_SWORD));

        cache.refundInventory(player);

        assertEquals(Material.IRON_SWORD, player.getInventory().getItem(0).getType());
    }

    private static Map<Integer, ItemStack> everySlot(ItemStack item) {
        final Map<Integer, ItemStack> slots = new HashMap<>();
        for (int slot = 0; slot < 9; slot++) {
            slots.put(slot, item);
        }
        return slots;
    }
}
