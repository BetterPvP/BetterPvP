package me.mykindos.betterpvp.shops.auctionhouse.menu;

import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.inventory.gui.AbstractPagedGui;
import me.mykindos.betterpvp.core.inventory.item.Item;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.ShopsComponent;
import me.mykindos.betterpvp.shops.ShopsHarness;
import me.mykindos.betterpvp.shops.auctionhouse.Auction;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionManager;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionState;
import me.mykindos.betterpvp.shops.auctionhouse.IAuctionDeliveryService;
import me.mykindos.betterpvp.shops.auctionhouse.menu.buttons.AuctionButton;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** Pricing and posting a listing, and browsing the listings, through the auction house menus. */
class AuctionMenusFlowTest {

    private PluginHarness<Shops, ShopsComponent> harness;
    private AuctionManager auctions;
    private PlayerMock seller;
    private PlayerMock buyer;
    /** Whether paying a seller lands, as when their account cannot be found. */
    private volatile boolean proceedsLand = true;

    @BeforeEach
    void setUp() {
        // Menu buttons are item views, which read default attribute modifiers, and a new listing is broadcast with its
        // item as a hover
        MockBukkitGaps.fillDefaultAttributeModifiers();
        MockBukkitGaps.fillItemHovers();
        harness = ShopsHarness.boot();
        auctions = harness.getComponent().auctionManager();
        auctions.setDeliveryService(new IAuctionDeliveryService() {
            @Override
            public CompletableFuture<Boolean> deliverAuction(UUID target, Auction delivered) {
                return CompletableFuture.completedFuture(true);
            }

            @Override
            public CompletableFuture<Boolean> deliverCurrency(UUID target, int amount, String reference) {
                return CompletableFuture.completedFuture(proceedsLand);
            }
        });
        seller = harness.join("Seller");
        buyer = harness.join("Buyer");
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void thePriceButtonsAddUpAndResetToNothing() {
        final ListingCreationMenu menu = new ListingCreationMenu(auctions, seller.getUniqueId(), new ItemStack(Material.DIAMOND));
        final Auction listing = listingOf(menu);

        click(menu.getItem(22), ClickType.LEFT);
        click(menu.getItem(22), ClickType.LEFT);
        click(menu.getItem(21), ClickType.LEFT);
        assertEquals(2_100, listing.getSellPrice());

        click(menu.getItem(23), ClickType.RIGHT);
        assertEquals(2_100, listing.getSellPrice(), "only a left click adds");

        click(menu.getItem(14), ClickType.LEFT);
        assertEquals(0, listing.getSellPrice());
    }

    @Test
    void postingAListingTakesTheItemAndPutsItOnSale() {
        final ItemStack diamonds = new ItemStack(Material.DIAMOND, 3);
        seller.getInventory().addItem(diamonds.clone());
        final ListingCreationMenu menu = new ListingCreationMenu(auctions, seller.getUniqueId(), diamonds);
        click(menu.getItem(22), ClickType.LEFT);

        click(menu.getItem(32), ClickType.LEFT);
        harness.tick();

        assertFalse(seller.getInventory().contains(Material.DIAMOND));
        assertTrue(auctions.getActiveAuctions().contains(listingOf(menu)));
    }

    @Test
    void aListingWithNoPriceIsNotPosted() {
        final ItemStack diamonds = new ItemStack(Material.DIAMOND, 3);
        seller.getInventory().addItem(diamonds.clone());
        final ListingCreationMenu menu = new ListingCreationMenu(auctions, seller.getUniqueId(), diamonds);

        click(menu.getItem(32), ClickType.LEFT);
        harness.tick();

        assertTrue(seller.getInventory().contains(Material.DIAMOND, 3));
        assertTrue(auctions.getActiveAuctions().isEmpty());
    }

    @Test
    void theListingsShowNewestFirstAndMyListingsShowOnlyMine() {
        final Auction older = list(seller, Material.DIAMOND, 100, 60_000);
        final Auction newer = list(seller, Material.EMERALD, 200, 120_000);
        final Auction others = list(buyer, Material.GOLD_INGOT, 300, 90_000);

        assertEquals(List.of(newer, others, older), listed(new AuctionListingMenu(auctions, null, buyer, null)));
        assertEquals(List.of(newer, older), listed(new AuctionListingMenu(auctions, null, seller,
                auction -> auction.getSeller().equals(seller.getUniqueId()))));
    }

    @Test
    void anExpiredOrCancelledListingIsNoLongerShownForSaleButStaysInMyListings() {
        final Auction expired = list(seller, Material.DIAMOND, 100, -1_000);
        final Auction open = list(seller, Material.EMERALD, 100, 60_000);
        final Auction cancelled = list(seller, Material.GOLD_INGOT, 100, 30_000);
        cancelled.setState(AuctionState.WITHDRAWN);

        assertEquals(List.of(open), listed(new AuctionListingMenu(auctions, null, buyer, null)));
        assertEquals(List.of(open, cancelled, expired), listed(new AuctionListingMenu(auctions, null, seller,
                auction -> auction.getSeller().equals(seller.getUniqueId()))));
    }

    @Test
    void aSoldListingIsNoLongerShownForSale() {
        final Auction sold = list(seller, Material.DIAMOND, 100, 60_000);
        harness.client(buyer).getGamer().saveProperty(GamerProperty.BALANCE, 1_000);
        proceedsLand = false;
        auctions.buyAuction(buyer, sold);
        harness.tick();
        assertTrue(sold.isSold());

        assertFalse(listed(new AuctionListingMenu(auctions, null, buyer, null)).contains(sold));
    }

    private Auction list(PlayerMock owner, Material material, int price, long expiresIn) {
        final Auction listing = new Auction(owner.getUniqueId(), new ItemStack(material));
        listing.setSellPrice(price);
        auctions.addNewAuction(owner, listing);
        listing.setExpiryTime(System.currentTimeMillis() + expiresIn);
        return listing;
    }

    private void click(Item button, ClickType type) {
        button.handleClick(type, seller, mock(InventoryClickEvent.class));
    }

    private static Auction listingOf(ListingCreationMenu menu) {
        return field(ListingCreationMenu.class, "auction", menu);
    }

    @SuppressWarnings("unchecked")
    private static List<Auction> listed(AuctionListingMenu menu) {
        final List<Item> buttons = field(AbstractPagedGui.class, "content", menu);
        return buttons.stream().map(button -> (Auction) field(AuctionButton.class, "auction", button)).toList();
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(Class<?> owner, String name, Object from) {
        try {
            final Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return (T) field.get(from);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
