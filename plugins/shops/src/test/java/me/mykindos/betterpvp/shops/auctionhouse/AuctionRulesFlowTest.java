package me.mykindos.betterpvp.shops.auctionhouse;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.ShopsComponent;
import me.mykindos.betterpvp.shops.ShopsHarness;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What stops a listing being bought or cancelled, through the real auction manager, its database and the ledger. */
class AuctionRulesFlowTest {

    private static final int PRICE = 200;

    private final List<UUID> itemsDeliveredTo = new CopyOnWriteArrayList<>();

    private PluginHarness<Shops, ShopsComponent> harness;
    private AuctionManager auctions;
    private PlayerMock seller;
    private PlayerMock buyer;
    private Gamer buyerGamer;
    private Auction auction;

    @BeforeEach
    void setUp() {
        harness = ShopsHarness.boot();
        auctions = harness.getComponent().auctionManager();
        auctions.setDeliveryService(new IAuctionDeliveryService() {
            @Override
            public CompletableFuture<Boolean> deliverAuction(UUID target, Auction delivered) {
                itemsDeliveredTo.add(target);
                return CompletableFuture.completedFuture(true);
            }

            @Override
            public CompletableFuture<Boolean> deliverCurrency(UUID target, int amount, String reference) {
                return CompletableFuture.completedFuture(true);
            }
        });

        seller = harness.join("Seller");
        buyer = harness.join("Buyer");
        buyerGamer = harness.client(buyer).getGamer();
        auction = list(seller, PRICE);
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void aBuyerWhoCannotAffordItLeavesTheListingOnSale() {
        buyerGamer.saveProperty(GamerProperty.BALANCE, PRICE - 1);

        auctions.buyAuction(buyer, auction);
        harness.tick();

        assertEquals(PRICE - 1, buyerGamer.getBalance());
        assertFalse(auction.isSold());
        assertTrue(itemsDeliveredTo.isEmpty());
        harness.await(() -> !auctions.isBuying(auction));

        // The released listing can still be bought by someone who can pay
        buyerGamer.saveProperty(GamerProperty.BALANCE, PRICE);
        auctions.buyAuction(buyer, auction);
        harness.tick();

        assertTrue(auction.isSold());
        assertEquals(0, buyerGamer.getBalance());
    }

    @Test
    void anExpiredListingCannotBeBought() {
        buyerGamer.saveProperty(GamerProperty.BALANCE, 1000);
        auction.setExpiryTime(System.currentTimeMillis() - 1);

        auctions.buyAuction(buyer, auction);
        harness.tick();

        assertEquals(1000, buyerGamer.getBalance());
        assertFalse(auction.isSold());
    }

    @Test
    void aSoldListingCannotBeBoughtAgainOrCancelled() {
        buyerGamer.saveProperty(GamerProperty.BALANCE, 1000);
        auctions.buyAuction(buyer, auction);
        harness.tick();

        auctions.buyAuction(buyer, auction);
        auctions.cancelAuction(seller, auction);
        harness.tick();

        assertEquals(1000 - PRICE, buyerGamer.getBalance());
        assertFalse(auction.isCancelled());
        assertEquals(List.of(buyer.getUniqueId()), itemsDeliveredTo);
    }

    @Test
    void aListingIsCancelledOnlyOnce() {
        auctions.cancelAuction(seller, auction);
        harness.tick();
        auctions.cancelAuction(seller, auction);
        harness.tick();

        assertTrue(auction.isCancelled());
        assertEquals(List.of(seller.getUniqueId()), itemsDeliveredTo);
    }

    @Test
    void cancellingASellersListingsLeavesEveryoneElses() {
        final Auction second = list(seller, 50);
        final Auction someoneElses = list(buyer, 75);

        auctions.cancelAllAuctions(seller.getUniqueId());
        harness.tick();

        assertTrue(auction.isCancelled());
        assertTrue(second.isCancelled());
        assertFalse(someoneElses.isCancelled());
        assertEquals(List.of(someoneElses), auctions.getActiveAuctions());
    }

    @Test
    void cancellingEveryListingHandsEachBackToItsSeller() {
        list(buyer, 75);

        auctions.cancelEveryAuction();
        harness.tick();

        assertTrue(auctions.getActiveAuctions().isEmpty());
        assertEquals(2, itemsDeliveredTo.size());
        assertTrue(itemsDeliveredTo.containsAll(List.of(seller.getUniqueId(), buyer.getUniqueId())));
    }

    @Test
    void aListingExpiresBackToItsSeller() {
        // The listing is handed back on the main thread, which runs when the server ticks
        final CompletableFuture<Boolean> expired = auctions.expire(auction);
        harness.tick();

        assertTrue(expired.getNow(false));
        assertTrue(auction.isCancelled());
        assertEquals(List.of(seller.getUniqueId()), itemsDeliveredTo);
    }

    private Auction list(PlayerMock owner, int price) {
        final Auction listing = new Auction(owner.getUniqueId(), new ItemStack(Material.DIAMOND, 3));
        listing.setSellPrice(price);
        auctions.addNewAuction(owner, listing);
        return listing;
    }
}
