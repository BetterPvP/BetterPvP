package me.mykindos.betterpvp.shops.shops.menus;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.components.shops.IShopItem;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.inventory.gui.AbstractPagedGui;
import me.mykindos.betterpvp.core.inventory.item.Item;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.ShopsComponent;
import me.mykindos.betterpvp.shops.ShopsHarness;
import me.mykindos.betterpvp.shops.shops.ShopManager;
import me.mykindos.betterpvp.shops.shops.menus.buttons.ChangeAmountButton;
import me.mykindos.betterpvp.shops.shops.menus.buttons.SetAmountButton;
import me.mykindos.betterpvp.shops.shops.menus.buttons.TransactionButton;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** Browsing a shopkeeper's items and buying or selling an amount of one through its menus. */
class ShopMenusFlowTest {

    private PluginHarness<Shops, ShopsComponent> harness;
    private ShopManager shops;
    private ShopContext context;
    private PlayerMock player;
    private Gamer gamer;
    private IShopItem cobblestone;

    @BeforeEach
    void setUp() {
        // Menu buttons are item views, which read default attribute modifiers
        MockBukkitGaps.fillDefaultAttributeModifiers();
        harness = ShopsHarness.boot();
        player = harness.join("Shopper");
        gamer = harness.client(player).getGamer();
        shops = harness.getComponent().shopManager();
        shops.whenLoaded().join();
        final List<IShopItem> all = shops.getShopItems().get().values().stream().flatMap(Collection::stream).toList();
        context = new ShopContext(shops.getItemFactory(), shops.getClientManager(), shops.getShopItemSellService(), all);
        cobblestone = all.stream().filter(item -> item.getItemKey().equals("minecraft:cobblestone")).findFirst().orElseThrow();
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void theAmountStaysBetweenOneAndAStack() {
        final ShopItemMenu menu = new ShopItemMenu(context, cobblestone, null);

        click(new ChangeAmountButton(menu, -5));
        assertEquals(1, menu.getAmount());

        click(new SetAmountButton(menu, 64));
        click(new ChangeAmountButton(menu, 5));
        assertEquals(64, menu.getAmount());

        click(new SetAmountButton(menu, 32));
        click(new ChangeAmountButton(menu, -3));
        assertEquals(29, menu.getAmount());
    }

    @Test
    void theBuyButtonBuysTheChosenAmount() {
        gamer.saveProperty(GamerProperty.BALANCE, 1_000);
        final ShopItemMenu menu = new ShopItemMenu(context, cobblestone, null);
        menu.setAmount(3);

        click(new TransactionButton(menu, true));
        harness.tick();

        assertEquals(1_000 - 3 * cobblestone.getBuyPrice(), gamer.getBalance());
        assertEquals(3, count(Material.COBBLESTONE));
    }

    @Test
    void theSellButtonSellsTheChosenAmount() {
        player.getInventory().addItem(new ItemStack(Material.COBBLESTONE, 10));
        final ShopItemMenu menu = new ShopItemMenu(context, cobblestone, null);
        menu.setAmount(4);

        click(new TransactionButton(menu, false));
        harness.tick();

        assertEquals(4 * cobblestone.getSellPrice(), gamer.getBalance());
        assertEquals(6, count(Material.COBBLESTONE));
    }

    @Test
    void aShopkeeperListsItsItemsInTheirOrderThenByPrice() {
        final List<IShopItem> stock = shops.getShopItems("Block Merchant");
        final ShopMenu menu = new ShopMenu("Block Merchant", stock, context);

        assertEquals(sorted(stock, Comparator.comparingInt(IShopItem::getOrder)), content(menu));

        menu.setSortMode(menu.getSortMode().next());
        menu.refresh();
        assertEquals(SortMode.PRICE_ASC, menu.getSortMode());
        assertEquals(sorted(stock, Comparator.comparingInt(IShopItem::getBuyPrice)), content(menu));

        menu.setSortMode(menu.getSortMode().next());
        menu.refresh();
        assertEquals(sorted(stock, Comparator.comparingInt(IShopItem::getBuyPrice).reversed()), content(menu));
        assertEquals(SortMode.ORDER, menu.getSortMode().next(), "the sort comes back round");
        assertEquals(SortMode.PRICE_DESC, SortMode.ORDER.previous());
    }

    @Test
    void searchingNarrowsTheListToMatchingItems() {
        final ShopMenu menu = new ShopMenu("Block Merchant", shops.getShopItems("Block Merchant"), context);

        menu.setNameFilter("cobble");
        menu.refresh();

        assertTrue(content(menu).contains(cobblestone));
        assertTrue(content(menu).size() < shops.getShopItems("Block Merchant").size());

        menu.setNameFilter("zzzzzz");
        menu.refresh();
        assertTrue(content(menu).isEmpty(), "nothing is like it");
        assertTrue(menu.containsShopItem(cobblestone));
        assertFalse(new ShopMenu("Nobody", List.of(), context).containsShopItem(cobblestone));
    }

    private void click(Item button) {
        button.handleClick(ClickType.LEFT, player, mock(InventoryClickEvent.class));
    }

    private static List<IShopItem> sorted(List<IShopItem> items, Comparator<IShopItem> order) {
        return items.stream().sorted(order).toList();
    }

    @SuppressWarnings("unchecked")
    private static List<IShopItem> content(ShopMenu menu) {
        try {
            final Field content = AbstractPagedGui.class.getDeclaredField("content");
            content.setAccessible(true);
            return (List<IShopItem>) content.get(menu);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private int count(Material material) {
        int total = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item != null && item.getType() == material) {
                total += item.getAmount();
            }
        }
        return total;
    }
}
