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
    private boolean sold;
    private boolean cancelled;
    private boolean delivered;
    /** Whether the seller has had the proceeds of the sale. True until the auction is sold. */
    private boolean proceedsPaid = true;
    /** Whether this server has seen the buyer's payment post. Until then the seller is owed nothing. */
    private boolean paymentPosted;
    private AuctionTransaction transaction;

    public Auction(UUID seller, ItemStack itemStack) {
        this(ID_GENERATOR.nextId(), seller, itemStack);
    }

    public boolean hasExpired() {
        return System.currentTimeMillis() >= expiryTime;
    }
}
