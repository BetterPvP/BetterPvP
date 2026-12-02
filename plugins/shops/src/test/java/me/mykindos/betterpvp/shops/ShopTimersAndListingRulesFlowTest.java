package me.mykindos.betterpvp.shops;

import me.mykindos.betterpvp.core.components.shops.IShopItem;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.inventory.InvUI;
import me.mykindos.betterpvp.shops.auctionhouse.Auction;
import me.mykindos.betterpvp.shops.auctionhouse.events.PlayerPrepareListingEvent;
import me.mykindos.betterpvp.shops.auctionhouse.menu.buttons.AuctionButton;
import me.mykindos.betterpvp.shops.shops.ShopManager;
import me.mykindos.betterpvp.shops.shops.ShopsFeature;
import me.mykindos.betterpvp.shops.shops.items.DynamicShopItem;
import me.mykindos.betterpvp.shops.shops.listeners.ShopListener;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shop's stock timers, which items may go to the auction house, and what a listing tells the player viewing it. */
class ShopTimersAndListingRulesFlowTest {

    private PluginHarness<Shops, ShopsComponent> harness;
    private ShopManager shops;
    private ShopListener shopListener;
    private PlayerMock seller;
    private PlayerMock browser;

    @BeforeEach
    void setUp() {
        // A listing's button is an item view, which reads default attribute modifiers
        MockBukkitGaps.fillDefaultAttributeModifiers();
        harness = ShopsHarness.boot();
        shops = harness.getComponent().shopManager();
        shops.whenLoaded().join();
        shopListener = (ShopListener) harness.getComponent().features().get(ShopsFeature.class).get()
                .listeners().iterator().next();
        seller = harness.join("Seller");
        browser = harness.join("Browser");
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void theRegularSaveWritesTheStockThisServerSold() {
        final DynamicShopItem item = firstDynamic(shops.getShopItems().get());
        final int sold = item.getCurrentStock() - 25;
        item.setCurrentStock(sold);

        shopListener.updateDynamicPrices();

        final DynamicShopItem saved = sameItem(shops.getShopItemRepository().getAllShopItems().join(), item);
        assertEquals(sold, saved.getCurrentStock());
    }

    @Test
    void theHourlyRefreshDriftsTheSharedStockAndLoadsIt() {
        // A price that moves refreshes any open shop window, and the window manager needs InvUI to know a plugin. InvUI
        // keeps the first one it is given for the whole run, and the manager only lists windows after that
        if (!invUiKnowsAPlugin()) {
            InvUI.getInstance().setPlugin(harness.getPlugin());
        }
        final DynamicShopItem item = firstDynamic(shops.getShopItems().get());
        item.setCurrentStock(0);
        shopListener.updateDynamicPrices();
        final int emptyBuyPrice = item.getBuyPrice();

        shopListener.refreshStocks();
        harness.await(() -> item.getCurrentStock() > 0);

        assertTrue(item.getBuyPrice() <= emptyBuyPrice, "more stock is never dearer");
    }

    @Test
    void anItemTheShopsSellCannotBeAuctioned() {
        final PlayerPrepareListingEvent cobblestone = prepare(new ItemStack(Material.COBBLESTONE, 32));
        final PlayerPrepareListingEvent dragonEgg = prepare(new ItemStack(Material.DRAGON_EGG));

        assertTrue(cobblestone.isCancelled());
        assertEquals("shops.listener.auctionhouse.cannot-list-shop-item", cobblestone.getCancelReason());
        assertFalse(dragonEgg.isCancelled(), "not sold in any shop");
    }

    @Test
    void aListingShowsItsPriceAndOffersCancellingOnlyToItsSeller() {
        final Auction listing = new Auction(seller.getUniqueId(), new ItemStack(Material.DIAMOND));
        listing.setSellPrice(250);
        listing.setExpiryTime(System.currentTimeMillis() + 60_000);

        final List<String> asSeller = keys(new AuctionButton(harness.getComponent().auctionManager(), listing, seller));
        final List<String> asBrowser = keys(new AuctionButton(harness.getComponent().auctionManager(), listing, browser));

        assertTrue(asSeller.contains("shops.menu.auction-listing.button.auction.price"));
        assertTrue(asSeller.contains("shops.menu.auction-listing.button.auction.action-purchase"));
        assertTrue(asSeller.contains("shops.menu.auction-listing.button.auction.action-cancel"));
        assertFalse(asBrowser.contains("shops.menu.auction-listing.button.auction.action-cancel"));
    }

    private static boolean invUiKnowsAPlugin() {
        try {
            InvUI.getInstance().getPlugin();
            return true;
        } catch (IllegalStateException | ExceptionInInitializerError | NoClassDefFoundError e) {
            return false;
        }
    }

    private PlayerPrepareListingEvent prepare(ItemStack item) {
        final PlayerPrepareListingEvent event = new PlayerPrepareListingEvent(seller, item);
        event.callEvent();
        return event;
    }

    private static DynamicShopItem firstDynamic(Map<String, List<IShopItem>> items) {
        return items.values().stream().flatMap(Collection::stream)
                .filter(DynamicShopItem.class::isInstance).map(DynamicShopItem.class::cast)
                .findFirst().orElseThrow();
    }

    private static DynamicShopItem sameItem(Map<String, List<IShopItem>> items, DynamicShopItem item) {
        return items.values().stream().flatMap(Collection::stream)
                .filter(other -> other.getId() == item.getId())
                .map(DynamicShopItem.class::cast)
                .findFirst().orElseThrow();
    }

    /** Every translation key in the button's lore. */
    private static List<String> keys(AuctionButton button) {
        final List<String> keys = new ArrayList<>();
        final ItemStack stack = button.getItemProvider().get();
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
}
