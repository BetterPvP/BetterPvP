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
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Listing, buying and cancelling an auction through the real auction manager, its database and the ledger. */
class AuctionFlowTest {

    private static final int PRICE = 200;

    private final List<UUID> itemsDeliveredTo = new CopyOnWriteArrayList<>();
    private final Map<UUID, Integer> proceeds = new ConcurrentHashMap<>();
    /** Whether paying the seller lands, as when their account cannot be found. */
    private volatile boolean proceedsLand = true;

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
                if (!proceedsLand) {
                    return CompletableFuture.completedFuture(false);
                }
                proceeds.merge(target, amount, Integer::sum);
                return CompletableFuture.completedFuture(true);
            }
        });

        seller = harness.join("Seller");
        buyer = harness.join("Buyer");
        buyerGamer = harness.client(buyer).getGamer();
        buyerGamer.saveProperty(GamerProperty.BALANCE, 1000);

        auction = new Auction(seller.getUniqueId(), new ItemStack(Material.DIAMOND, 3));
        auction.setSellPrice(PRICE);
        auctions.addNewAuction(seller, auction);
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void aListingIsStoredAndOnSale() {
        assertTrue(auctions.getActiveAuctions().contains(auction));
        assertTrue(auctions.getAuctionRepository().getAll().stream()
                .anyMatch(stored -> stored.getAuctionID() == auction.getAuctionID()));
    }

    @Test
    void buyingPaysTheSellerAndHandsTheBuyerTheItem() {
        auctions.buyAuction(buyer, auction);
        harness.tick();

        assertEquals(1000 - PRICE, buyerGamer.getBalance());
        assertEquals(List.of(buyer.getUniqueId()), itemsDeliveredTo);
        assertEquals((int) (PRICE * 0.95), proceeds.get(seller.getUniqueId()));
        assertTrue(auction.isSold());
        assertFalse(auctions.getActiveAuctions().contains(auction));
    }

    @Test
    void aCancelledListingGoesBackToTheSellerAndCannotBeBought() {
        auctions.cancelAuction(seller, auction);
        harness.tick();

        assertTrue(auction.isCancelled());
        assertEquals(List.of(seller.getUniqueId()), itemsDeliveredTo);
        assertTrue(storedListing().isEmpty(), "a cancelled listing handed back is off the books");

        auctions.buyAuction(buyer, auction);
        harness.tick();

        assertEquals(1000, buyerGamer.getBalance());
        assertEquals(List.of(seller.getUniqueId()), itemsDeliveredTo);
    }

    @Test
    void aSaleStillOwingItsSellerIsReadBackFromTheDatabaseUntilPaid() {
        proceedsLand = false;
        auctions.buyAuction(buyer, auction);
        harness.tick();

        // What a restart reads, through the repository and the database rather than this server's memory
        final Auction stored = storedListing().orElseThrow(() -> new AssertionError("the unpaid sale was not loaded"));
        assertEquals(AuctionState.DELIVERED, stored.getState());

        proceedsLand = true;
        auctions.payProceeds(auction);
        harness.tick();

        assertEquals((int) (PRICE * 0.95), proceeds.get(seller.getUniqueId()));
        assertTrue(storedListing().isEmpty(), "a delivered and paid sale is off the books");
    }

    @Test
    void aClaimedSaleNamesItsBuyerAndOwesNoOneUntilItsPaymentPosts() {
        assertTrue(auctions.getAuctionRepository().claimSale(auction, buyer.getUniqueId()).join());

        final Auction stored = storedListing().orElseThrow();
        assertEquals(AuctionState.CLAIMED, stored.getState());
        assertEquals(buyer.getUniqueId(), stored.getTransaction().getBuyer());
    }

    @Test
    void aRestartBetweenTheClaimAndThePaymentFinishesTheSaleOnce() {
        auctions.getAuctionRepository().claimSale(auction, buyer.getUniqueId()).join();
        // What a restarted server holds
        final Auction stored = storedListing().orElseThrow();
        auctions.getActiveAuctions().clear();
        auctions.getActiveAuctions().add(stored);

        auctions.resumePurchase(stored);
        harness.await(() -> stored.getState() == AuctionState.SETTLED);
        harness.tick();

        assertEquals(1000 - PRICE, buyerGamer.getBalance());
        assertEquals(List.of(buyer.getUniqueId()), itemsDeliveredTo);
        assertEquals((int) (PRICE * 0.95), proceeds.get(seller.getUniqueId()));
    }

    @Test
    void aReleasedSaleForgetsItsBuyer() {
        auctions.getAuctionRepository().claimSale(auction, buyer.getUniqueId()).join();
        auctions.getAuctionRepository().releaseSale(auction).join();

        final Auction stored = storedListing().orElseThrow();
        assertFalse(stored.isSold());
        assertNull(stored.getTransaction());
    }

    @Test
    void aMoveHappensOnlyFromTheStateItLeaves() {
        final var repository = auctions.getAuctionRepository();
        assertTrue(repository.move(auction, AuctionState.LISTED, AuctionState.WITHDRAWN).join());

        assertTrue(repository.move(auction, AuctionState.WITHDRAWN, AuctionState.RETURNED).join());
        assertFalse(repository.move(auction, AuctionState.WITHDRAWN, AuctionState.RETURNED).join(),
                "a second server took it too");

        assertTrue(repository.move(auction, AuctionState.RETURNED, AuctionState.WITHDRAWN).join());
        assertTrue(repository.move(auction, AuctionState.WITHDRAWN, AuctionState.RETURNED).join());
        assertTrue(storedListing().isEmpty(), "a returned listing is off the books");
    }

    private Optional<Auction> storedListing() {
        return auctions.getAuctionRepository().getAll().stream()
                .filter(stored -> stored.getAuctionID() == auction.getAuctionID())
                .findFirst();
    }
}
