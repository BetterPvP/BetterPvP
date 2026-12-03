package me.mykindos.betterpvp.shops.auctionhouse.listeners;

import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionFixture;
import me.mykindos.betterpvp.shops.auctionhouse.IAuctionDeliveryService;
import me.mykindos.betterpvp.shops.auctionhouse.Auction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
    void anUnsoldListingThatExpiresGoesBackToItsSellerOnce() {
        house.auction.setExpiryTime(System.currentTimeMillis() - 1);

        listener.processAuctions();
        listener.processAuctions();

        assertEquals(List.of(house.seller), house.deliveredTo);
        assertEquals(AuctionFixture.CANCELLED, house.row.get());
    }
}
