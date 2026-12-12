package me.mykindos.betterpvp.shops.shops.menus;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.components.shops.IShopItem;
import me.mykindos.betterpvp.core.components.shops.ShopCurrency;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.inventory.inventory.VirtualInventory;
import me.mykindos.betterpvp.core.inventory.item.Item;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.ShopsComponent;
import me.mykindos.betterpvp.shops.ShopsHarness;
import me.mykindos.betterpvp.shops.shops.ShopManager;
import me.mykindos.betterpvp.shops.shops.menus.buttons.SellAllSlot;
import me.mykindos.betterpvp.shops.shops.menus.buttons.ShopMenuItemButton;
import me.mykindos.betterpvp.shops.shops.menus.buttons.SortButton;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** Trading a stack at a time from the shop list, the sort button, and how prices and currencies are shown. */
class ShopStacksAndPricesFlowTest {

    private PluginHarness<Shops, ShopsComponent> harness;
    private ShopManager shops;
    private ShopContext context;
    private List<IShopItem> all;
    private PlayerMock player;
    private Gamer gamer;
    private IShopItem cobblestone;

    @BeforeEach
    void setUp() {
        // Menu buttons are item views, which read default attribute modifiers
        MockBukkitGaps.fillDefaultAttributeModifiers();
        harness = ShopsHarness.boot();
        player = harness.join("Trader");
        gamer = harness.client(player).getGamer();
        shops = harness.getComponent().shopManager();
        shops.whenLoaded().join();
        all = shops.getShopItems().get().values().stream().flatMap(Collection::stream).toList();
        context = new ShopContext(shops.getItemFactory(), shops.getClientManager(), shops.getShopItemSellService(), all);
        cobblestone = item("minecraft:cobblestone");
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void shiftLeftClickBuysAWholeStack() {
        gamer.saveProperty(GamerProperty.BALANCE, 64 * cobblestone.getBuyPrice() + 5);

        click(new ShopMenuItemButton(menu(), cobblestone), ClickType.SHIFT_LEFT);
        harness.tick();

        assertEquals(5, gamer.getBalance());
        assertEquals(64, count(Material.COBBLESTONE));
    }

    @Test
    void shiftRightClickSellsAWholeStack() {
        player.getInventory().addItem(new ItemStack(Material.COBBLESTONE, 64), new ItemStack(Material.COBBLESTONE, 10));

        click(new ShopMenuItemButton(menu(), cobblestone), ClickType.SHIFT_RIGHT);
        harness.tick();

        assertEquals(64 * cobblestone.getSellPrice(), gamer.getBalance());
        assertEquals(10, count(Material.COBBLESTONE));
    }

    @Test
    void theSortButtonStepsForwardOnALeftClickAndBackOnARightClick() {
        final ShopMenu menu = menu();
        final SortButton sort = new SortButton(menu);

        click(sort, ClickType.LEFT);
        assertEquals(SortMode.PRICE_ASC, menu.getSortMode());
        click(sort, ClickType.RIGHT);
        click(sort, ClickType.RIGHT);
        assertEquals(SortMode.PRICE_DESC, menu.getSortMode());
    }

    @Test
    void anItemIsSoldForCoinsUnlessItsShopAsksForBark() {
        assertEquals(ShopCurrency.COINS, context.getCurrency(cobblestone));
        assertEquals(ShopCurrency.BARK, context.getCurrency(item("core:power_axe")));
    }

    @Test
    void anItemOnDisplayShowsItsSellPriceOnlyWhenTheShopBuysIt() {
        final List<String> sellable = keys(context.createDisplayStack(cobblestone, 1).get());
        final List<String> notSellable = keys(context.createDisplayStack(item("core:power_axe"), 1).get());

        assertTrue(sellable.contains("shops.menu.shop.label.buy"));
        assertTrue(sellable.contains("shops.menu.shop.label.sell"));
        assertTrue(notSellable.contains("shops.menu.shop.label.buy"));
        assertFalse(notSellable.contains("shops.menu.shop.label.sell"));
    }

    @Test
    void aStackStagedToSellShowsWhatItFetchesOrThatItCannotBeSold() {
        final SellAllMenu menu = new SellAllMenu(context, null);
        final VirtualInventory staged = menu.getInventory();
        staged.setItem(null, 0, new ItemStack(Material.COBBLESTONE, 10));
        staged.setItem(null, 1, new ItemStack(Material.BEDROCK));

        final List<String> cobble = keys(new SellAllSlot(menu, staged, 0).getItemStack("en_us"));
        final List<String> bedrock = keys(new SellAllSlot(menu, staged, 1).getItemStack("en_us"));

        assertTrue(cobble.contains("shops.menu.sell-all.slot.stack-price"));
        assertFalse(cobble.contains("shops.menu.sell-all.slot.cannot-sell"));
        assertTrue(bedrock.contains("shops.menu.sell-all.slot.cannot-sell"));
    }

    private ShopMenu menu() {
        return new ShopMenu("Block Merchant", shops.getShopItems("Block Merchant"), context);
    }

    private void click(Item button, ClickType type) {
        button.handleClick(type, player, mock(InventoryClickEvent.class));
    }

    private IShopItem item(String key) {
        return all.stream().filter(item -> item.getItemKey().equals(key)).findFirst().orElseThrow();
    }

    /** Every translation key in the item's lore. */
    private static List<String> keys(ItemStack stack) {
        final List<String> keys = new ArrayList<>();
        Objects.requireNonNullElse(stack.lore(), List.<Component>of()).forEach(line -> collect(line, keys));
        return keys;
    }

    private static void collect(Component component, List<String> keys) {
        if (component instanceof TranslatableComponent translatable) {
            keys.add(translatable.key());
            translatable.arguments().forEach(argument -> collect(argument.asComponent(), keys));
        }
        component.children().forEach(child -> collect(child, keys));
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
