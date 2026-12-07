package me.mykindos.betterpvp.shops.auctionhouse;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import lombok.Setter;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.economy.ledger.LedgerParty;
import me.mykindos.betterpvp.core.framework.economy.ledger.Movement;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.logging.item.ItemAction;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.auctionhouse.events.AuctionBuyEvent;
import me.mykindos.betterpvp.shops.auctionhouse.events.AuctionCancelEvent;
import me.mykindos.betterpvp.shops.auctionhouse.repository.AuctionRepository;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

@Singleton
@Getter
@CustomLog
public class AuctionManager {

    private final ItemRegistry itemRegistry;
    private final ItemTrail itemTrail;
    private final ItemFactory itemFactory;
    private final ClientManager clientManager;
    private final AuctionRepository auctionRepository;
    private final Ledger ledger;
    private final Shops plugin;

    private final List<Auction> activeAuctions = new ArrayList<>();
    /** Listings whose purchase is waiting on the ledger, so a second click cannot buy them again. */
    private final Set<Long> buying = ConcurrentHashMap.newKeySet();
    /** Auctions whose item is being delivered, so a delivery that takes a while is not started twice. */
    private final Set<Long> delivering = ConcurrentHashMap.newKeySet();
    /** Auctions whose proceeds are on their way to the seller. */
    private final Set<Long> paying = ConcurrentHashMap.newKeySet();

    @Setter
    private IAuctionDeliveryService deliveryService = new DefaultAuctionDeliveryService();

    @Inject
    AuctionManager(ItemRegistry itemRegistry, ItemTrail itemTrail, ItemFactory itemFactory, ClientManager clientManager,
                   AuctionRepository auctionRepository, Ledger ledger, Shops plugin) {
        this.ledger = ledger;
        this.plugin = plugin;
        this.itemRegistry = itemRegistry;
        this.itemTrail = itemTrail;
        this.itemFactory = itemFactory;
        this.clientManager = clientManager;
        this.auctionRepository = auctionRepository;
        activeAuctions.addAll(auctionRepository.getAll());
    }

    /**
     * Lists an item on the auction house
     * @param player the player listing the auction
     * @param auction the auction being listed
     */
    public void addNewAuction(@NotNull Player player, @NotNull Auction auction) {
        auction.setExpiryTime(System.currentTimeMillis() + auction.getListingDuration().getDuration());
        getAuctionRepository().save(auction);
        getActiveAuctions().add(auction);

        itemFactory.fromItemStack(auction.getItemStack()).ifPresent(itemInstance -> {
            itemInstance.getComponent(UUIDProperty.class).ifPresent(uuidProperty -> {
                final UUID uuid = uuidProperty.getUniqueId();
                log.info("{} listed ({}) on the auction house for ${}", player.getName(), uuid, auction.getSellPrice())
                        .setAction("ITEM_AUCTION_CREATE")
                        .addItemContext(itemRegistry, itemInstance)
                        .addContext(LogContext.CURRENCY, String.valueOf(auction.getSellPrice()))
                        .addClientContext(player).submit();
                itemTrail.step(ItemAction.AUCTION_CREATE, itemInstance).by(player)
                        .detail(String.valueOf(auction.getSellPrice())).record();
            });
        });
        UtilMessage.message(player, "core.prefix.auction-house", "shops.auctionhouse.listing-created");
        log.info("{} has created a listing for {} for ${}", player.getName(), auction.getItemStack().getType().name(), auction.getSellPrice()).setAction("ITEM_AUCTION_LIST").submit();
    }

    public void buyAuction(Player player, Auction auction) {
        AuctionBuyEvent auctionBuyEvent = UtilServer.callEvent(new AuctionBuyEvent(player, auction));
        if (auctionBuyEvent.isCancelled()) {
            UtilMessage.message(player, "core.prefix.auction-house", auctionBuyEvent.getCancelReason());
            return;
        }

        if(auctionBuyEvent.getAuction().isCancelled()) {
            UtilMessage.message(player, "core.prefix.auction-house", "shops.auctionhouse.auction-cancelled");
            return;
        }

        if (auction.hasExpired()) {
            UtilMessage.message(player, "core.prefix.auction-house", "shops.auctionhouse.auction-expired");
            return;
        }

        if (auction.isSold() || !buying.add(auction.getAuctionID())) {
            UtilMessage.message(player, "core.prefix.auction-house", "shops.auctionhouse.already-sold");
            return;
        }

        // The row is the one authority every server shares, so a cancel anywhere either beats this buy or loses to it
        final Client buyer = clientManager.search().online(player);
        auctionRepository.claimSale(auction).thenAccept(claimed -> UtilServer.runTask(plugin, () -> {
            if (!claimed) {
                buying.remove(auction.getAuctionID());
                UtilMessage.message(player, "core.prefix.auction-house", "shops.auctionhouse.already-sold");
                return;
            }
            pay(player, buyer, auction);
        }));
    }

    private void pay(Player player, Client buyer, Auction auction) {
        // The reference makes the listing sell once across every server.
        final Movement payment = new Movement(LedgerParty.of(buyer.getGamer()), LedgerParty.system(LedgerAccounts.AUCTION_HOUSE),
                auction.getSellPrice(), "auction.buy");
        ledger.post(List.of(payment), "auction:" + auction.getAuctionID()).thenAccept(receipt -> {
            switch (receipt.getStatus()) {
                case POSTED -> {
                    completePurchase(player, auction);
                    buying.remove(auction.getAuctionID());
                }
                case UNAVAILABLE -> {
                    // The payment may have landed, so the listing stays this buyer's and the same posting is sent
                    // again, which lands it at most once
                    UtilMessage.message(player, "core.prefix.auction-house", "core.ledger.unavailable");
                    UtilServer.runTaskLater(plugin, () -> pay(player, buyer, auction), 600L); // half a minute
                }
                case DUPLICATE -> {
                    // Another buyer's payment landed under this listing, so it stays sold
                    log.error("Auction {} was already paid for by someone else", auction.getAuctionID()).submit();
                    buying.remove(auction.getAuctionID());
                    UtilMessage.message(player, "core.prefix.auction-house", "shops.auctionhouse.already-sold");
                }
                default -> {
                    auctionRepository.releaseSale(auction).thenRun(() -> buying.remove(auction.getAuctionID()));
                    UtilMessage.message(player, "core.prefix.auction-house",
                            receipt.getStatus() == LedgerStatus.INSUFFICIENT_FUNDS
                                    ? "shops.listener.auctionhouse.insufficient-funds" : "core.ledger.unavailable");
                }
            }
        });
    }

    /**
     * Pays the seller their share of a sale that has not reached them yet. The payment is named after the auction, so
     * paying again after it landed moves nothing.
     */
    public void payProceeds(Auction auction) {
        if (auction.isProceedsPaid() || !paying.add(auction.getAuctionID())) {
            return;
        }
        getDeliveryService().deliverCurrency(auction.getSeller(), (int) (auction.getSellPrice() * 0.95),
                "auction-proceeds:" + auction.getAuctionID()).whenComplete((paid, failure) -> {
            paying.remove(auction.getAuctionID());
            if (failure == null && Boolean.TRUE.equals(paid)) {
                auction.setProceedsPaid(true);
                auctionRepository.setProceedsPaid(auction);
            }
        });
    }

    /** Whether a purchase of the auction is waiting on the database or the ledger. */
    public boolean isBuying(Auction auction) {
        return buying.contains(auction.getAuctionID());
    }

    private void completePurchase(Player player, Auction auction) {
        auction.setSold(true);
        // The expiry pass hands a sold listing to this buyer when its first delivery fails
        auction.setTransaction(new AuctionTransaction(auction.getAuctionID(), player.getUniqueId()));
        getAuctionRepository().saveAuctionTransaction(player.getUniqueId(), auction);

        auction.setProceedsPaid(false);
        payProceeds(auction);

        deliverAuction(player.getUniqueId(), auction).thenAccept(delivered -> {
            // An unpaid seller keeps the listing on the books until the next pass pays them
            if (delivered && auction.isProceedsPaid()) {
                getActiveAuctions().remove(auction);
            }
        });

        itemFactory.fromItemStack(auction.getItemStack()).ifPresent(itemInstance -> {
            itemInstance.getComponent(UUIDProperty.class).ifPresent(uuidProperty -> {
                final UUID uuid = uuidProperty.getUniqueId();
                log.info("{} bought ({}) on the auction house for ${}", player.getName(), uuid, auction.getSellPrice())
                        .setAction("ITEM_AUCTION_BUY")
                        .addItemContext(itemRegistry, itemInstance)
                        .addContext(LogContext.CURRENCY, String.valueOf(auction.getSellPrice()))
                        .addClientContext(player).submit();
                itemTrail.step(ItemAction.AUCTION_BUY, itemInstance).by(player)
                        .detail(String.valueOf(auction.getSellPrice())).record();
            });
        });
    }

    public void cancelAuction(Player player, Auction auction) {
        AuctionCancelEvent auctionCancelEvent = UtilServer.callEvent(new AuctionCancelEvent(player, auction));
        if (auctionCancelEvent.isCancelled()) {
            UtilMessage.message(player, "core.prefix.auction-house", auctionCancelEvent.getCancelReason());
            return;
        }

        if (auction.isSold() || auction.isDelivered() || isBuying(auction)) {
            UtilMessage.message(player, "core.prefix.auction-house", "shops.auctionhouse.already-sold");
            return;
        }

        if(auction.isCancelled()) {
            UtilMessage.message(player, "core.prefix.auction-house", "shops.auctionhouse.already-cancelled");
            return;
        }

        withdraw(auction).thenAccept(withdrawn -> {
            if (!withdrawn) {
                UtilMessage.message(player, "core.prefix.auction-house", "shops.auctionhouse.already-sold");
                return;
            }
            itemFactory.fromItemStack(auction.getItemStack()).ifPresent(itemInstance -> {
                itemInstance.getComponent(UUIDProperty.class).ifPresent(uuidProperty -> {
                    final UUID uuid = uuidProperty.getUniqueId();
                    log.info("{} canceled ({}) on the auction house", player.getName(), uuid)
                            .setAction("ITEM_AUCTION_CANCEL")
                            .addItemContext(itemRegistry, itemInstance)
                            .addClientContext(player).submit();
                    itemTrail.step(ItemAction.AUCTION_CANCEL, itemInstance).by(player).record();
                });
            });
        });
    }

    public void cancelAllAuctions(UUID seller) {
        for (Auction auction : List.copyOf(activeAuctions)) {
            if (auction.getSeller().equals(seller)) {
                withdrawLogged(auction);
            }
        }
    }

    /**
     * Ends a listing whose time ran out unsold and hands the item back to its seller. Claims the row the way a cancel
     * does, so a buy on another server and the expiry cannot both win.
     */
    public CompletableFuture<Boolean> expire(Auction auction) {
        return withdraw(auction);
    }

    /** Cancels every listing this server knows of and hands each item back to its seller. */
    public void cancelEveryAuction() {
        for (Auction auction : List.copyOf(activeAuctions)) {
            withdrawLogged(auction);
        }
    }

    private void withdrawLogged(Auction auction) {
        withdraw(auction).thenAccept(withdrawn -> {
            if (!withdrawn) {
                return;
            }
            itemFactory.fromItemStack(auction.getItemStack()).ifPresent(itemInstance -> {
                itemInstance.getComponent(UUIDProperty.class).ifPresent(uuidProperty -> {
                    final UUID uuid = uuidProperty.getUniqueId();
                    log.info("({})'s Auction was cancelled", uuid)
                            .setAction("ITEM_AUCTION_CANCEL")
                            .addItemContext(itemRegistry, itemInstance)
                            .submit();
                    itemTrail.step(ItemAction.AUCTION_CANCEL, itemInstance).record();
                });
            });
        });
    }

    /**
     * Cancels the auction unless a buy claimed it first, then hands the item back to the seller on the main thread.
     *
     * @return whether this call cancelled it
     */
    private CompletableFuture<Boolean> withdraw(Auction auction) {
        final CompletableFuture<Boolean> withdrawn = new CompletableFuture<>();
        auctionRepository.claimCancel(auction).thenAccept(claimed -> UtilServer.runTask(plugin, () -> {
            if (claimed) {
                auction.setCancelled(true);
                deliverAuction(auction.getSeller(), auction).thenAccept(delivered -> {
                    if (delivered) {
                        getActiveAuctions().remove(auction);
                    } else {
                        log.warn("Failed to deliver cancelled auction {}", auction.getAuctionID()).submit();
                    }
                });
            }
            withdrawn.complete(claimed);
        }));
        return withdrawn;
    }

    /** Delivers the auction's item to {@code target}, completing with whether it was delivered. */
    public CompletableFuture<Boolean> deliverAuction(UUID target, Auction auction) {
        if (!delivering.add(auction.getAuctionID())) {
            return CompletableFuture.completedFuture(false);
        }
        return deliveryService.deliverAuction(target, auction).handle((delivered, error) -> {
            delivering.remove(auction.getAuctionID());
            if (error != null) {
                log.error("Failed to deliver auction {}", auction.getAuctionID(), error).submit();
                return false;
            }
            if (delivered) {
                auction.setDelivered(true);
                auctionRepository.setDelivered(auction, true);
            }
            return delivered;
        });
    }

}
