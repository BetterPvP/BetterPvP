package me.mykindos.betterpvp.shops.auctionhouse;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.shops.auctionhouse.commands.AuctionHouseCommand;
import me.mykindos.betterpvp.shops.auctionhouse.commands.CancelAllAuctionsCommand;
import me.mykindos.betterpvp.shops.auctionhouse.listeners.AuctionListener;
import me.mykindos.betterpvp.shops.auctionhouse.listeners.AuctionStatListener;
import me.mykindos.betterpvp.shops.auctionhouse.listeners.RuneAuctionListener;

/**
 * Listing, buying and expiring auctions, and the auction house commands.
 */
public final class AuctionHouseFeature extends BaseFeature {

    @Inject
    AuctionHouseFeature(AuctionListener auctionListener, AuctionStatListener statListener,
                        RuneAuctionListener runeListener, AuctionHouseCommand auctionHouseCommand,
                        CancelAllAuctionsCommand cancelAllCommand) {
        listen(auctionListener, statListener, runeListener);
        command(auctionHouseCommand, cancelAllCommand);
    }

}
