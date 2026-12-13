package me.mykindos.betterpvp.shops.shops.listeners;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.components.shops.IShopItem;
import me.mykindos.betterpvp.core.components.shops.ShopCurrency;
import me.mykindos.betterpvp.core.components.shops.events.PlayerBuyItemEvent;
import me.mykindos.betterpvp.core.components.shops.events.PlayerSellItemEvent;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.inventory.inventory.ReferencingInventory;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.ShopsComponent;
import me.mykindos.betterpvp.shops.ShopsHarness;
import me.mykindos.betterpvp.shops.shops.ShopManager;
import me.mykindos.betterpvp.shops.shops.items.DynamicShopItem;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rules a shopkeeper trades by: dynamic prices, full inventories and items the shop won't buy. */
class ShopRulesFlowTest {

    private PluginHarness<Shops, ShopsComponent> harness;
    private ShopManager shops;
    private PlayerMock player;
    private Gamer gamer;

    @BeforeEach
    void setUp() {
        harness = ShopsHarness.boot();
        player = harness.join("Trader");
        gamer = harness.client(player).getGamer();
        shops = harness.getComponent().shopManager();
        shops.whenLoaded().join();
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void everyDynamicPriceStaysBetweenItsEndsAndBuyingAlwaysCostsMoreThanSelling() {
        final List<DynamicShopItem> dynamic = dynamicItems();
        assertFalse(dynamic.isEmpty(), "the seeded shops have dynamic items");

        for (DynamicShopItem item : dynamic) {
            item.setCurrentStock(0);
            final int highestBuy = item.getBuyPrice();
            final int highestSell = item.getSellPrice();
            item.setCurrentStock(item.getMaxStock());
            final int lowestBuy = item.getBuyPrice();
            final int lowestSell = item.getSellPrice();

            for (int step = 0; step <= 200; step++) {
                item.setCurrentStock(item.getMaxStock() * step / 200);
                final String where = item.getItemKey() + " at stock " + item.getCurrentStock();
                assertTrue(item.getBuyPrice() >= lowestBuy && item.getBuyPrice() <= highestBuy, where + " buys for " + item.getBuyPrice());
                assertTrue(item.getSellPrice() >= lowestSell && item.getSellPrice() <= highestSell, where + " sells for " + item.getSellPrice());
                assertTrue(item.getBuyPrice() > item.getSellPrice(), where + " would buy back for what it sells");
            }
        }
    }

    @Test
    void scarceStockCostsMoreThanPlentifulStock() {
        for (DynamicShopItem item : dynamicItems()) {
            item.setCurrentStock(item.getBaseStock() / 2);
            final int scarceBuy = item.getBuyPrice();
            final int scarceSell = item.getSellPrice();
            item.setCurrentStock(item.getBaseStock() + (item.getMaxStock() - item.getBaseStock()) / 2);

            assertTrue(scarceBuy >= item.getBuyPrice(), item.getItemKey() + " buy price");
            assertTrue(scarceSell >= item.getSellPrice(), item.getItemKey() + " sell price");
        }
    }

    @Test
    void buyingADynamicItemTakesItFromTheStockAtItsCurrentPrice() {
        final DynamicShopItem item = dynamicItems().getFirst();
        final int stock = item.getCurrentStock();
        final int price = item.getBuyPrice();
        gamer.saveProperty(GamerProperty.BALANCE, price * 3);

        final PlayerBuyItemEvent event = buy(item, 3);

        assertFalse(event.isCancelled());
        assertEquals(stock - 3, item.getCurrentStock());
        assertEquals(0, gamer.getBalance());
    }

    @Test
    void aFullInventoryRefusesThePurchaseAndKeepsTheCoins() {
        final IShopItem cobblestone = item("minecraft:cobblestone");
        gamer.saveProperty(GamerProperty.BALANCE, 1_000);
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.DIRT));
        }

        final PlayerBuyItemEvent event = buy(cobblestone, 1);

        assertTrue(event.isCancelled());
        assertEquals("shops.purchase.inventory-full", event.getCancelReason());
        assertEquals(1_000, gamer.getBalance());
    }

    @Test
    void anItemTheShopPaysNothingForCannotBeSold() {
        final IShopItem unsellable = allItems().stream()
                .filter(item -> !(item instanceof DynamicShopItem) && item.getSellPrice() == 0)
                .findFirst().orElseThrow();

        final PlayerSellItemEvent event = sell(unsellable, 1);

        assertTrue(event.isCancelled());
        assertEquals("shops.sell.cannot-sell", event.getCancelReason());
    }

    @Test
    void anItemMarkedNotSellableIsNotCountedTowardsASale() {
        final IShopItem cobblestone = item("minecraft:cobblestone");
        final ItemStack marked = new ItemStack(Material.COBBLESTONE, 5);
        marked.editMeta(meta -> meta.getPersistentDataContainer()
                .set(CoreNamespaceKeys.SHOP_NOT_SELLABLE, PersistentDataType.BOOLEAN, true));
        player.getInventory().addItem(marked);

        final PlayerSellItemEvent event = sell(cobblestone, 1);

        assertTrue(event.isCancelled());
        assertEquals("shops.sell.not_enough_items", event.getCancelReason());
        assertEquals(0, gamer.getBalance());
    }

    private PlayerBuyItemEvent buy(IShopItem item, int amount) {
        final PlayerBuyItemEvent event = new PlayerBuyItemEvent(player, gamer, item, new ItemStack(Material.STONE), ShopCurrency.COINS);
        event.setRequestedAmount(amount);
        event.callEvent();
        return event;
    }

    private PlayerSellItemEvent sell(IShopItem item, int amount) {
        final PlayerSellItemEvent event = new PlayerSellItemEvent(player, gamer, item,
                ReferencingInventory.fromStorageContents(player.getInventory()), ShopCurrency.COINS);
        event.setRequestedAmount(amount);
        event.callEvent();
        return event;
    }

    private IShopItem item(String key) {
        return allItems().stream().filter(item -> item.getItemKey().equals(key)).findFirst().orElseThrow();
    }

    private List<DynamicShopItem> dynamicItems() {
        return allItems().stream().filter(DynamicShopItem.class::isInstance).map(DynamicShopItem.class::cast).toList();
    }

    private List<IShopItem> allItems() {
        return shops.getShopItems().get().values().stream().flatMap(Collection::stream).toList();
    }
}
