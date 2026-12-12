package me.mykindos.betterpvp.shops.auctionhouse;

/**
 * Where an auction is in its life. A sale goes LISTED, CLAIMED, PAID, DELIVERED, SETTLED, and a listing that ends
 * unsold goes LISTED, WITHDRAWN, RETURNED. The database holds the state every server shares, and each step moves it
 * only from the state the step leaves, so two servers cannot both take it.
 */
public enum AuctionState {

    /** On sale. */
    LISTED,
    /** A buyer took it and their payment is on its way, or a restart left it unknown whether the payment landed. */
    CLAIMED,
    /** The buyer paid. The item is still to reach them. */
    PAID,
    /** The buyer has the item. The seller's proceeds are still to reach them. */
    DELIVERED,
    /** The seller has been paid, and nothing is left to do. */
    SETTLED,
    /** Cancelled or expired unsold. The item is still to go back to its seller. */
    WITHDRAWN,
    /** The item is back with its seller, and nothing is left to do. */
    RETURNED;

    /** Whether a buyer took it. */
    public boolean isSold() {
        return this == CLAIMED || this == PAID || this == DELIVERED || this == SETTLED;
    }

    /** Whether it ended unsold. */
    public boolean isWithdrawn() {
        return this == WITHDRAWN || this == RETURNED;
    }

    /** Whether the item has left the auction house, to its buyer or back to its seller. */
    public boolean isHandedOver() {
        return this == DELIVERED || this == SETTLED || this == RETURNED;
    }
}
