package me.mykindos.betterpvp.shops.auctionhouse;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.shops.auctionhouse.data.ListingDuration;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

import static me.mykindos.betterpvp.core.utilities.SnowflakeIdGenerator.ID_GENERATOR;

@Data
@RequiredArgsConstructor
public class Auction {

    private final long auctionID;
    private final UUID seller;
    private final ItemStack itemStack;
    private int sellPrice;
    private ListingDuration listingDuration = ListingDuration.THREE_DAYS;
    private long expiryTime;
    /** This server's copy of the state the database holds. */
    private AuctionState state = AuctionState.LISTED;
    private AuctionTransaction transaction;

    public Auction(UUID seller, ItemStack itemStack) {
        this(ID_GENERATOR.nextId(), seller, itemStack);
    }

    public boolean isSold() {
        return state.isSold();
    }

    public boolean isCancelled() {
        return state.isWithdrawn();
    }

    public boolean hasExpired() {
        return System.currentTimeMillis() >= expiryTime;
    }

    /**
     * Whether a buyer can still take it. A sold or withdrawn listing stays in the active auctions until its item and
     * proceeds are handed over, and an expired one until the expiry pass withdraws it.
     */
    public boolean isForSale() {
        return state == AuctionState.LISTED && !hasExpired();
    }
}
