package me.mykindos.betterpvp.shops.auctionhouse.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.shops.auctionhouse.Auction;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionManager;
import me.mykindos.betterpvp.shops.auctionhouse.events.AuctionBuyEvent;
import me.mykindos.betterpvp.shops.auctionhouse.events.AuctionCancelEvent;
import me.mykindos.betterpvp.shops.auctionhouse.events.AuctionCreateEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Singleton
public class AuctionListener implements Listener {

    private final ClientManager clientManager;
    private final AuctionManager auctionManager;

    @Inject
    AuctionListener(ClientManager clientManager, AuctionManager auctionManager) {
        this.clientManager = clientManager;
        this.auctionManager = auctionManager;
    }

    @UpdateEvent(delay = 10000)
    public void processAuctions() {
        for (Auction auction : List.copyOf(auctionManager.getActiveAuctions())) {
            auctionManager.payProceeds(auction);
            if (auction.isDelivered()) {
                if (auction.isProceedsPaid()) {
                    auctionManager.getActiveAuctions().remove(auction);
                }
                continue;
            }
            // Returning it to the seller now would hand it over a second time when the buyer's payment lands
            if (auctionManager.isBuying(auction)) {
                continue;
            }
            // A sale a restart interrupted is finished before anyone is paid or handed anything
            if (auction.isSold() && !auction.isPaymentPosted()) {
                auctionManager.resumePurchase(auction);
                continue;
            }
            // A sold listing belongs to its buyer, expired or not
            if (auction.isSold()) {
                if (auction.getTransaction() != null) {
                    removeOnceDelivered(auction,
                            auctionManager.deliverAuction(auction.getTransaction().getBuyer(), auction));
                }
            } else if (auction.isCancelled()) {
                removeOnceDelivered(auction, auctionManager.deliverAuction(auction.getSeller(), auction));
            } else if (auction.hasExpired()) {
                auctionManager.expire(auction);
            }
        }
    }

    private void removeOnceDelivered(Auction auction, CompletableFuture<Boolean> delivery) {
        delivery.thenAccept(delivered -> {
            if (delivered && auction.isProceedsPaid()) {
                auctionManager.getActiveAuctions().remove(auction);
            }
        });
    }

    @EventHandler
    public void onAuctionBuy(AuctionBuyEvent event) {
        Client client = clientManager.search().online(event.getPlayer());
        if (client.getGamer().getBalance() < event.getAuction().getSellPrice()) {
            event.cancel("shops.listener.auctionhouse.insufficient-funds");
            return;
        }

        if (!auctionManager.getActiveAuctions().contains(event.getAuction())) {
            event.cancel("shops.listener.auctionhouse.no-exists");
        }
    }

    @EventHandler
    public void onAuctionCreate(AuctionCreateEvent event) {
        if (event.getAuction().getSellPrice() <= 0) {
            event.cancel("shops.listener.auctionhouse.invalid-price");
            return;
        }

        if (event.getAuction().getSellPrice() > 1_000_000_000) {
            event.cancel("shops.listener.auctionhouse.price-too-high");
            return;
        }
    }

    @EventHandler
    public void onCancel(AuctionCancelEvent event) {
        if (event.getAuction().isDelivered()) {
            event.cancel("shops.listener.auctionhouse.already-delivered");
        }
    }

}
