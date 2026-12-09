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
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.auctionhouse.events.AuctionBuyEvent;
import me.mykindos.betterpvp.shops.auctionhouse.events.AuctionCancelEvent;
import me.mykindos.betterpvp.shops.auctionhouse.repository.AuctionRepository;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
    /** Sales loaded from the database whose purchase this server has tried to finish. */
    private final Set<Long> resumed = ConcurrentHashMap.newKeySet();

    @Setter
    private IAuctionDeliveryService deliveryService = new DefaultAuctionDeliveryService();

    @Inject
    AuctionManager(ItemRegistry itemRegistry, ItemFactory itemFactory, ClientManager clientManager,
                   AuctionRepository auctionRepository, Ledger ledger, Shops plugin) {
        this.ledger = ledger;
        this.plugin = plugin;
        this.itemRegistry = itemRegistry;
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
        auctionRepository.claimSale(auction, player.getUniqueId()).thenAccept(claimed -> UtilServer.runTask(plugin, () -> {
            if (!claimed) {
                buying.remove(auction.getAuctionID());
                UtilMessage.message(player, "core.prefix.auction-house", "shops.auctionhouse.already-sold");
                return;
            }
            auction.setTransaction(new AuctionTransaction(auction.getAuctionID(), player.getUniqueId()));
            pay(player.getUniqueId(), LedgerParty.of(buyer.getGamer()), auction, false);
        }));
    }

    /**
     * Finishes a sale a restart interrupted between claiming it and seeing the buyer's payment post. The payment is sent
     * again under the same reference: if it landed before, nothing moves and the sale completes; if it did not, it lands
     * now or the listing opens again.
     */
    public void resumePurchase(Auction auction) {
        final AuctionTransaction transaction = auction.getTransaction();
        if (!auction.isSold() || auction.isPaymentPosted() || transaction == null
                || !resumed.add(auction.getAuctionID()) || !buying.add(auction.getAuctionID())) {
            return;
        }
        clientManager.search().offline(transaction.getBuyer()).thenAccept(client -> UtilServer.runTask(plugin, () -> {
            if (client.isEmpty()) {
                // Asked again on the next pass
                resumed.remove(auction.getAuctionID());
                buying.remove(auction.getAuctionID());
                return;
            }
            pay(transaction.getBuyer(), LedgerParty.of(client.get().getGamer()), auction, true);
        }));
    }

    /**
     * Sends the buyer's payment. The ledger sends it again while its answer is lost, so the buyer is told it is still
     * going through.
     *
     * @param resuming whether an earlier attempt, from before a restart, may have landed. A resumed payment the ledger
     *                 could not be asked about keeps the listing this buyer's, and the next pass asks again.
     */
    private void pay(UUID buyerId, LedgerParty buyer, Auction auction, boolean resuming) {
        // The reference makes the listing sell once across every server.
        final Movement payment = new Movement(buyer, LedgerParty.system(LedgerAccounts.AUCTION_HOUSE),
                auction.getSellPrice(), "auction.buy");
        ledger.post(List.of(payment), "auction:" + auction.getAuctionID(),
                () -> message(Bukkit.getPlayer(buyerId), "core.ledger.waiting")).thenAccept(receipt -> {
            final Player player = Bukkit.getPlayer(buyerId);
            if (resuming && receipt.getStatus() == LedgerStatus.UNAVAILABLE) {
                resumed.remove(auction.getAuctionID());
                buying.remove(auction.getAuctionID());
                return;
            }
            switch (receipt.getStatus()) {
                case POSTED -> {
                    completePurchase(buyerId, auction);
                    buying.remove(auction.getAuctionID());
                }
                case DUPLICATE -> {
                    // A different payment landed under this listing. Only its claimant pays under it, so this should
                    // not happen. The listing stays sold and owes no one until someone looks
                    log.error("Auction {} was already paid for by someone else", auction.getAuctionID()).submit();
                    buying.remove(auction.getAuctionID());
                    message(player, "shops.auctionhouse.already-sold");
                }
                default -> {
                    auctionRepository.releaseSale(auction).thenRun(() -> UtilServer.runTask(plugin, () -> {
                        auction.setSold(false);
                        auction.setTransaction(null);
                        auction.setProceedsPaid(true);
                        buying.remove(auction.getAuctionID());
                    }));
                    message(player, receipt.getStatus() == LedgerStatus.INSUFFICIENT_FUNDS
                            ? "shops.listener.auctionhouse.insufficient-funds" : "core.ledger.unavailable");
                }
            }
        });
    }

    private static void message(@Nullable Player player, String key) {
        if (player != null) {
            UtilMessage.message(player, "core.prefix.auction-house", key);
        }
    }

    /**
     * Pays the seller their share of a sale that has not reached them yet. The payment is named after the auction, so
     * paying again after it landed moves nothing. A sale whose buyer's payment this server has not seen post owes
     * nothing yet.
     */
    public void payProceeds(Auction auction) {
        if (auction.isProceedsPaid() || !auction.isPaymentPosted() || !paying.add(auction.getAuctionID())) {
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

    private void completePurchase(UUID buyerId, Auction auction) {
        auction.setSold(true);
        auction.setPaymentPosted(true);
        // The expiry pass hands a sold listing to this buyer when its first delivery fails
        auction.setTransaction(new AuctionTransaction(auction.getAuctionID(), buyerId));

        auction.setProceedsPaid(false);
        payProceeds(auction);

        deliverAuction(buyerId, auction).thenAccept(delivered -> {
            // An unpaid seller keeps the listing on the books until the next pass pays them
            if (delivered && auction.isProceedsPaid()) {
                getActiveAuctions().remove(auction);
            }
        });

        itemFactory.fromItemStack(auction.getItemStack()).ifPresent(itemInstance -> {
            itemInstance.getComponent(UUIDProperty.class).ifPresent(uuidProperty -> {
                final UUID uuid = uuidProperty.getUniqueId();
                log.info("{} bought ({}) on the auction house for ${}", buyerId, uuid, auction.getSellPrice())
                        .setAction("ITEM_AUCTION_BUY")
                        .addItemContext(itemRegistry, itemInstance)
                        .addContext(LogContext.CURRENCY, String.valueOf(auction.getSellPrice()))
                        .addContext(LogContext.CLIENT, buyerId.toString()).submit();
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

    /**
     * Delivers the auction's item to {@code target}, completing with whether it is delivered, here or by another server.
     * Every server that holds the listing may try, so the delivery is taken in the database first and given back if
     * the item does not reach anyone.
     */
    public CompletableFuture<Boolean> deliverAuction(UUID target, Auction auction) {
        if (!delivering.add(auction.getAuctionID())) {
            return CompletableFuture.completedFuture(false);
        }
        final CompletableFuture<Boolean> result = new CompletableFuture<>();
        auctionRepository.claimDelivery(auction).whenComplete((claimed, claimError) -> UtilServer.runTask(plugin, () -> {
            if (claimError != null) {
                delivering.remove(auction.getAuctionID());
                log.error("Failed to take the delivery of auction {}", auction.getAuctionID(), claimError).submit();
                result.complete(false);
                return;
            }
            if (!claimed) {
                // Another server delivered it
                delivering.remove(auction.getAuctionID());
                auction.setDelivered(true);
                result.complete(true);
                return;
            }
            deliveryService.deliverAuction(target, auction).handle((delivered, error) -> {
                if (error != null) {
                    log.error("Failed to deliver auction {}", auction.getAuctionID(), error).submit();
                }
                final boolean handedOver = error == null && Boolean.TRUE.equals(delivered);
                if (handedOver) {
                    auction.setDelivered(true);
                    delivering.remove(auction.getAuctionID());
                    result.complete(true);
                } else {
                    auctionRepository.releaseDelivery(auction).whenComplete((ignored, releaseError) -> {
                        delivering.remove(auction.getAuctionID());
                        result.complete(false);
                    });
                }
                return null;
            });
        }));
        return result;
    }

}
