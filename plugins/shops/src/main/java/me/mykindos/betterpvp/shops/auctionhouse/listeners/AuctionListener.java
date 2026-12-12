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
            switch (auction.getState()) {
                case LISTED -> {
                    if (auction.hasExpired()) {
                        auctionManager.expire(auction);
                    }
                }
                case CLAIMED -> auctionManager.resumePurchase(auction);
                case PAID -> auctionManager.deliverToBuyer(auction);
                case DELIVERED -> auctionManager.payProceeds(auction);
                case WITHDRAWN -> auctionManager.returnToSeller(auction);
                case SETTLED, RETURNED -> auctionManager.getActiveAuctions().remove(auction);
            }
        }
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
        if (event.getAuction().getState().isHandedOver()) {
            event.cancel("shops.listener.auctionhouse.already-delivered");
        }
    }

}
