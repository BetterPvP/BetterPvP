package me.mykindos.betterpvp.shops.shops.menus;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.shops.IShopItem;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.ShopsComponent;
import me.mykindos.betterpvp.shops.ShopsHarness;
import me.mykindos.betterpvp.shops.shops.ShopManager;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Selling everything staged in the sell-all menu at once, through the real shop listener and ledger. */
class SellAllFlowTest {

    private PluginHarness<Shops, ShopsComponent> harness;
    private PlayerMock player;
    private Gamer gamer;
    private IShopItem cobblestone;
    private SellAllMenu menu;

    @BeforeEach
    void setUp() {
        // The menu's placeholder is an item view, which reads default attribute modifiers
        MockBukkitGaps.fillDefaultAttributeModifiers();
        harness = ShopsHarness.boot();
        player = harness.join("Hoarder");
        gamer = harness.client(player).getGamer();
        final ShopManager shops = harness.getComponent().shopManager();
        shops.whenLoaded().join();

        final List<IShopItem> all = shops.getShopItems().get().values().stream().flatMap(Collection::stream).toList();
        cobblestone = all.stream().filter(item -> item.getItemKey().equals("minecraft:cobblestone")).findFirst().orElseThrow();
        menu = new SellAllMenu(new ShopContext(shops.getItemFactory(), shops.getClientManager(),
                shops.getShopItemSellService(), all), null);
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void theTotalIsWhatTheSellableStacksFetch() {
        stage(0, new ItemStack(Material.COBBLESTONE, 10));
        stage(1, new ItemStack(Material.COBBLESTONE, 5));
        stage(2, new ItemStack(Material.BEDROCK, 1));

        assertEquals(15 * cobblestone.getSellPrice(), menu.getTotalPrice());
        assertTrue(menu.containsShopItem(cobblestone));
    }

    @Test
    void sellingAllPaysForTheSellableStacksAndHandsTheRestBack() {
        stage(0, new ItemStack(Material.COBBLESTONE, 10));
        stage(1, new ItemStack(Material.COBBLESTONE, 5));
        stage(2, new ItemStack(Material.BEDROCK, 1));

        menu.sellAll(player);
        harness.tick();

        assertEquals(15 * cobblestone.getSellPrice(), gamer.getBalance());
        assertTrue(player.getInventory().contains(Material.BEDROCK));
        for (ItemStack staged : menu.getInventory().getItems()) {
            assertNull(staged);
        }
    }

    @Test
    void sellingNothingPaysNothing() {
        menu.sellAll(player);
        harness.tick();

        assertEquals(0, gamer.getBalance());
        assertEquals(0, menu.getTotalPrice());
        assertFalse(menu.containsShopItem(cobblestone));
    }

    private void stage(int slot, ItemStack item) {
        menu.getInventory().setItem(null, slot, item);
    }
}
