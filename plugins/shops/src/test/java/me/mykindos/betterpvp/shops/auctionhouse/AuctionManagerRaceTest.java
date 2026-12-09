package me.mykindos.betterpvp.shops.auctionhouse;

import me.mykindos.betterpvp.ledger.LedgerStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static me.mykindos.betterpvp.shops.auctionhouse.AuctionFixture.CANCELLED;
import static me.mykindos.betterpvp.shops.auctionhouse.AuctionFixture.OPEN;
import static me.mykindos.betterpvp.shops.auctionhouse.AuctionFixture.SOLD;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** A buy waiting on the ledger and a cancel by the seller must not both hand the item over. */
class AuctionManagerRaceTest {

    private final AuctionFixture house = new AuctionFixture();

    @Test
    void aCancelWhileTheBuyIsWaitingOnTheLedgerDeliversTheItemOnce() {
        house.manager.buyAuction(house.buyer, house.auction);
        house.manager.cancelAuction(house.sellerPlayer, house.auction);
        house.ledger.answer(LedgerStatus.POSTED);

        assertEquals(List.of(house.buyerId), house.deliveredTo, "the item was handed to " + house.deliveredTo);
    }

    @Test
    void aBuyOfAnAuctionCancelledOnAnotherServerTakesNoPayment() {
        house.row.set(CANCELLED);

        house.manager.buyAuction(house.buyer, house.auction);

        assertEquals(0, house.ledger.pending.size());
        assertEquals(List.of(), house.deliveredTo);
    }

    @Test
    void aPaymentThatFailsLeavesTheAuctionOpenForItsSeller() {
        house.manager.buyAuction(house.buyer, house.auction);
        house.ledger.answer(LedgerStatus.INSUFFICIENT_FUNDS);
        assertEquals(OPEN, house.row.get());

        house.manager.cancelAuction(house.sellerPlayer, house.auction);
        assertEquals(List.of(house.seller), house.deliveredTo);
    }

    @Test
    void aBuyStillWaitingOnTheLedgerKeepsTheListingAndCompletesWhenTheLedgerAnswers() {
        house.manager.buyAuction(house.buyer, house.auction);
        // The ledger sends the payment again while its answer is lost, so the listing stays the buyer's
        assertEquals(SOLD, house.row.get());

        house.manager.cancelAuction(house.sellerPlayer, house.auction);
        assertEquals(List.of(), house.deliveredTo);

        house.ledger.answer(LedgerStatus.POSTED);
        assertEquals(List.of(house.buyerId), house.deliveredTo);
    }

    @Test
    void aBuyTheLedgerCouldNotBeAskedAboutOpensTheListingAgain() {
        house.manager.buyAuction(house.buyer, house.auction);
        house.ledger.answer(LedgerStatus.UNAVAILABLE);

        assertEquals(OPEN, house.row.get());
    }

    @Test
    void anExpiredListingCannotBeBought() {
        house.auction.setExpiryTime(System.currentTimeMillis() - 1);

        house.manager.buyAuction(house.buyer, house.auction);

        assertEquals(0, house.ledger.pending.size());
        assertEquals(OPEN, house.row.get());
    }
}
