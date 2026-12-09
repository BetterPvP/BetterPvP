package me.mykindos.betterpvp.shops.auctionhouse.listeners;

import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionFixture;
import me.mykindos.betterpvp.shops.auctionhouse.IAuctionDeliveryService;
import me.mykindos.betterpvp.shops.auctionhouse.Auction;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionTransaction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Listings the house settles on its timer: a sold one always goes to its buyer, an expired one to its seller. */
class AuctionListenerTest {

    private final AuctionFixture house = new AuctionFixture();
    private final AuctionListener listener = new AuctionListener(house.clientManager, house.manager);

    @Test
    void aSoldListingThatExpiresBeforeItsBuyerGetsItStillGoesToTheBuyer() {
        // The first delivery to the buyer fails
        final boolean[] locked = {true};
        house.manager.setDeliveryService(new IAuctionDeliveryService() {
            @Override
            public CompletableFuture<Boolean> deliverAuction(UUID target, Auction auction) {
                if (locked[0]) {
                    return CompletableFuture.completedFuture(false);
                }
                house.deliveredTo.add(target);
                return CompletableFuture.completedFuture(true);
            }

            @Override
            public CompletableFuture<Boolean> deliverCurrency(UUID target, int amount, String reference) {
                return CompletableFuture.completedFuture(true);
            }
        });
        house.manager.buyAuction(house.buyer, house.auction);
        house.ledger.answer(LedgerStatus.POSTED);

        house.auction.setExpiryTime(System.currentTimeMillis() - 1);
        locked[0] = false;
        listener.processAuctions();

        assertEquals(List.of(house.buyerId), house.deliveredTo);
    }

    @Test
    void proceedsThatDidNotLandArePaidOnALaterPassAndOnlyOnce() {
        house.proceedsLand = false;
        house.manager.buyAuction(house.buyer, house.auction);
        house.ledger.answer(LedgerStatus.POSTED);
        assertEquals(List.of(house.buyerId), house.deliveredTo);
        assertEquals(List.of(), house.proceedsPaidTo);

        house.proceedsLand = true;
        listener.processAuctions();
        listener.processAuctions();

        assertEquals(List.of(house.seller), house.proceedsPaidTo);
    }

    @Test
    void aSaleARestartInterruptedPaysItsSellerOnlyOnceTheBuyersPaymentPosts() {
        restartedMidPurchase();

        listener.processAuctions();
        assertEquals(List.of(), house.proceedsPaidTo, "the seller was paid before the buyer's payment posted");
        assertEquals(List.of(), house.deliveredTo);

        house.ledger.answer(LedgerStatus.POSTED);

        assertEquals(List.of(house.seller), house.proceedsPaidTo);
        assertEquals(List.of(house.buyerId), house.deliveredTo);
    }

    @Test
    void aSaleARestartInterruptedWhoseBuyerCannotPayOpensAgain() {
        restartedMidPurchase();

        listener.processAuctions();
        house.ledger.answer(LedgerStatus.INSUFFICIENT_FUNDS);
        listener.processAuctions();

        assertEquals(List.of(), house.proceedsPaidTo);
        assertEquals(List.of(), house.deliveredTo);
        assertEquals(AuctionFixture.OPEN, house.row.get());
        assertFalse(house.auction.isSold());
    }

    @Test
    void aSaleARestartInterruptedStaysTheBuyersWhileTheLedgerCannotBeAskedAndFinishesOnALaterPass() {
        restartedMidPurchase();

        listener.processAuctions();
        // The payment may have landed before the restart, so the listing is not opened again
        house.ledger.answer(LedgerStatus.UNAVAILABLE);
        assertEquals(AuctionFixture.SOLD, house.row.get());
        assertEquals(List.of(), house.proceedsPaidTo);

        listener.processAuctions();
        house.ledger.answer(LedgerStatus.POSTED);

        assertEquals(List.of(house.seller), house.proceedsPaidTo);
        assertEquals(List.of(house.buyerId), house.deliveredTo);
    }

    @Test
    void anItemAnotherServerDeliveredIsNotDeliveredAgain() {
        house.row.set(AuctionFixture.CANCELLED);
        house.auction.setCancelled(true);
        house.deliveredRow.set(true);

        listener.processAuctions();

        assertEquals(List.of(), house.deliveredTo);
        assertTrue(house.auction.isDelivered());
        assertFalse(house.manager.getActiveAuctions().contains(house.auction));
    }

    @Test
    void aDeliveryThatFailsIsGivenBackAndTriedAgain() {
        final boolean[] locked = {true};
        house.manager.setDeliveryService(new IAuctionDeliveryService() {
            @Override
            public CompletableFuture<Boolean> deliverAuction(UUID target, Auction auction) {
                if (locked[0]) {
                    return CompletableFuture.completedFuture(false);
                }
                house.deliveredTo.add(target);
                return CompletableFuture.completedFuture(true);
            }
        });
        house.row.set(AuctionFixture.CANCELLED);
        house.auction.setCancelled(true);

        listener.processAuctions();
        assertFalse(house.deliveredRow.get(), "a failed delivery keeps the claim");

        locked[0] = false;
        listener.processAuctions();
        assertEquals(List.of(house.seller), house.deliveredTo);
        assertTrue(house.deliveredRow.get());
    }

    /** What a server reads back after a restart between claiming the sale and seeing the payment post. */
    private void restartedMidPurchase() {
        house.row.set(AuctionFixture.SOLD);
        house.auction.setSold(true);
        house.auction.setProceedsPaid(false);
        house.auction.setTransaction(new AuctionTransaction(house.auction.getAuctionID(), house.buyerId));
    }

    @Test
    void anUnsoldListingThatExpiresGoesBackToItsSellerOnce() {
        house.auction.setExpiryTime(System.currentTimeMillis() - 1);

        listener.processAuctions();
        listener.processAuctions();

        assertEquals(List.of(house.seller), house.deliveredTo);
        assertEquals(AuctionFixture.CANCELLED, house.row.get());
    }
}
