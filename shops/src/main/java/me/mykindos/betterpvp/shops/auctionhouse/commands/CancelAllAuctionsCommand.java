package me.mykindos.betterpvp.shops.auctionhouse.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionManager;

/**
 * Cancels every active auction and sends each item back to its seller.
 */
@Singleton
public class CancelAllAuctionsCommand extends BrigadierCommand {

    private final AuctionManager auctionManager;

    @Inject
    public CancelAllAuctionsCommand(ClientManager clientManager, AuctionManager auctionManager) {
        super(clientManager, "cancelallauctions", "shops.command.cancel-all-auctions.description");
        this.auctionManager = auctionManager;
        anySender(this::run);
    }

    private void run(CommandInput input) {
        auctionManager.getActiveAuctions().forEach(auction -> {
            auction.setCancelled(true);
            auctionManager.getAuctionRepository().setCancelled(auction, true);
            if (auctionManager.getDeliveryService().deliverAuction(auction.getSeller(), auction)) {
                auctionManager.getAuctionRepository().setDelivered(auction, true);
            }
        });
        auctionManager.getActiveAuctions().clear();
    }
}
