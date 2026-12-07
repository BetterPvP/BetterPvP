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
    private final ItemTrail itemTrail;
    private final ItemFactory itemFactory;
    private final ClientManager clientManager;
    private final AuctionRepository auctionRepository;
    private final Ledger ledger;
    private final Shops plugin;

    private final List<Auction> activeAuctions = new ArrayList<>();
    /**
     * Auctions this server has a step under way for, so the next pass or a second click does not start it again. The
     * state in the database keeps other servers out.
     */
    private final Set<Long> busy = ConcurrentHashMap.newKeySet();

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

        if (auction.getState() != AuctionState.LISTED || !busy.add(auction.getAuctionID())) {
            UtilMessage.message(player, "core.prefix.auction-house", "shops.auctionhouse.already-sold");
            return;
        }

        // The row is the one authority every server shares, so a cancel anywhere either beats this buy or loses to it
        final Client buyer = clientManager.search().online(player);
        auctionRepository.claimSale(auction, player.getUniqueId()).thenAccept(claimed -> UtilServer.runTask(plugin, () -> {
            if (!claimed) {
                busy.remove(auction.getAuctionID());
                UtilMessage.message(player, "core.prefix.auction-house", "shops.auctionhouse.already-sold");
                return;
            }
            auction.setState(AuctionState.CLAIMED);
            auction.setTransaction(new AuctionTransaction(auction.getAuctionID(), player.getUniqueId()));
            pay(player.getUniqueId(), LedgerParty.of(buyer.getGamer()), auction, false);
        }));
    }

    /**
     * Finishes a claimed sale whose buyer's payment this server has not seen post, such as one a restart interrupted.
     * The payment is sent again under the same reference: if it landed before, nothing moves and the sale goes on. If
     * it did not, it lands now or the listing opens again.
     */
    public void resumePurchase(Auction auction) {
        final AuctionTransaction transaction = auction.getTransaction();
        if (auction.getState() != AuctionState.CLAIMED || transaction == null || !busy.add(auction.getAuctionID())) {
            return;
        }
        clientManager.search().offline(transaction.getBuyer()).thenAccept(client -> UtilServer.runTask(plugin, () -> {
            if (client.isEmpty()) {
                // Asked again on the next pass
                busy.remove(auction.getAuctionID());
                return;
            }
            pay(transaction.getBuyer(), LedgerParty.of(client.get().getGamer()), auction, true);
        }));
    }

    /**
     * Sends the buyer's payment. The ledger sends it again while its answer is lost, so the buyer is told it is still
     * going through.
     *
     * @param resuming whether an earlier attempt may have landed. A resumed payment the ledger could not be asked about
     *                 keeps the listing this buyer's, and the next pass asks again.
     */
    private void pay(UUID buyerId, LedgerParty buyer, Auction auction, boolean resuming) {
        // The reference makes the listing sell once across every server.
        final Movement payment = new Movement(buyer, LedgerParty.system(LedgerAccounts.AUCTION_HOUSE),
                auction.getSellPrice(), "auction.buy");
        ledger.post(List.of(payment), "auction:" + auction.getAuctionID(),
                () -> message(Bukkit.getPlayer(buyerId), "core.ledger.waiting")).thenAccept(receipt -> {
            final Player player = Bukkit.getPlayer(buyerId);
            if (resuming && receipt.getStatus() == LedgerStatus.UNAVAILABLE) {
                busy.remove(auction.getAuctionID());
                return;
            }
            switch (receipt.getStatus()) {
                case POSTED -> move(auction, AuctionState.CLAIMED, AuctionState.PAID, () -> {
                    logPurchase(buyerId, auction);
                    deliverToBuyer(auction);
                });
                case DUPLICATE -> {
                    // A different payment landed under this listing. Only its claimant pays under it, so this should
                    // not happen. The listing stays claimed and owes no one until someone looks
                    log.error("Auction {} was already paid for by someone else", auction.getAuctionID()).submit();
                    busy.remove(auction.getAuctionID());
                    activeAuctions.remove(auction);
                    message(player, "shops.auctionhouse.already-sold");
                }
                default -> {
                    auctionRepository.releaseSale(auction).thenAccept(released -> UtilServer.runTask(plugin, () -> {
                        // A sale the database did not reopen stays claimed, and the next pass asks the ledger again
                        if (released) {
                            auction.setState(AuctionState.LISTED);
                            auction.setTransaction(null);
                        }
                        busy.remove(auction.getAuctionID());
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
     * Pays the seller their share of a sale whose buyer has the item. The payment is named after the auction, so
     * paying again after it landed moves nothing.
     */
    public void payProceeds(Auction auction) {
        if (auction.getState() != AuctionState.DELIVERED || !busy.add(auction.getAuctionID())) {
            return;
        }
        getDeliveryService().deliverCurrency(auction.getSeller(), (int) (auction.getSellPrice() * 0.95),
                "auction-proceeds:" + auction.getAuctionID()).whenComplete((paid, failure) -> {
            if (failure == null && Boolean.TRUE.equals(paid)) {
                move(auction, AuctionState.DELIVERED, AuctionState.SETTLED, () -> activeAuctions.remove(auction));
            } else {
                busy.remove(auction.getAuctionID());
            }
        });
    }

    /** Whether a step of the auction, such as a purchase waiting on the ledger, is under way on this server. */
    public boolean isBusy(Auction auction) {
        return busy.contains(auction.getAuctionID());
    }

    /**
     * Moves the auction from {@code from} to {@code to} and runs {@code next} once it moved. A move another server
     * made first means that server carries the auction on, so this one lets it go. A move the database could not make
     * is tried again on the next pass.
     *
     * @return whether this call moved it
     */
    private CompletableFuture<Boolean> move(Auction auction, AuctionState from, AuctionState to, Runnable next) {
        final CompletableFuture<Boolean> result = new CompletableFuture<>();
        auctionRepository.move(auction, from, to).whenComplete((moved, error) -> UtilServer.runTask(plugin, () -> {
            busy.remove(auction.getAuctionID());
            if (error != null) {
                log.warn("Could not move auction {} from {} to {}", auction.getAuctionID(), from, to, error).submit();
                result.complete(false);
                return;
            }
            if (!moved) {
                activeAuctions.remove(auction);
                result.complete(false);
                return;
            }
            auction.setState(to);
            next.run();
            result.complete(true);
        }));
        return result;
    }

    private void logPurchase(UUID buyerId, Auction auction) {
        itemFactory.fromItemStack(auction.getItemStack()).ifPresent(itemInstance -> {
            itemInstance.getComponent(UUIDProperty.class).ifPresent(uuidProperty -> {
                final UUID uuid = uuidProperty.getUniqueId();
                log.info("{} bought ({}) on the auction house for ${}", buyerId, uuid, auction.getSellPrice())
                        .setAction("ITEM_AUCTION_BUY")
                        .addItemContext(itemRegistry, itemInstance)
                        .addContext(LogContext.CURRENCY, String.valueOf(auction.getSellPrice()))
                        .addContext(LogContext.CLIENT, buyerId.toString()).submit();
                itemTrail.step(ItemAction.AUCTION_BUY, itemInstance).by(buyerId)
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

        if (auction.isSold() || isBusy(auction)) {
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
     * Cancels the auction unless a buy claimed it first, then hands the item back to the seller.
     *
     * @return whether this call cancelled it
     */
    private CompletableFuture<Boolean> withdraw(Auction auction) {
        if (auction.getState() != AuctionState.LISTED || !busy.add(auction.getAuctionID())) {
            return CompletableFuture.completedFuture(false);
        }
        return move(auction, AuctionState.LISTED, AuctionState.WITHDRAWN, () -> returnToSeller(auction));
    }

    /** Hands a paid-for item to its buyer, then pays the seller. */
    public void deliverToBuyer(Auction auction) {
        final AuctionTransaction transaction = auction.getTransaction();
        if (transaction == null) {
            log.error("Auction {} was paid for by no one it knows of", auction.getAuctionID()).submit();
            return;
        }
        hand(auction, transaction.getBuyer(), AuctionState.PAID, AuctionState.DELIVERED, () -> payProceeds(auction));
    }

    /** Hands a withdrawn item back to its seller. */
    public void returnToSeller(Auction auction) {
        hand(auction, auction.getSeller(), AuctionState.WITHDRAWN, AuctionState.RETURNED,
                () -> activeAuctions.remove(auction));
    }

    /**
     * Hands the item to {@code target}. Every server that holds the auction may try, so the auction is moved on before
     * the item goes, and moved back if it reaches no one.
     */
    private void hand(Auction auction, UUID target, AuctionState from, AuctionState to, Runnable next) {
        if (auction.getState() != from || !busy.add(auction.getAuctionID())) {
            return;
        }
        auctionRepository.move(auction, from, to).whenComplete((taken, takeError) -> UtilServer.runTask(plugin, () -> {
            if (takeError != null || !taken) {
                busy.remove(auction.getAuctionID());
                if (takeError != null) {
                    log.error("Failed to take the delivery of auction {}", auction.getAuctionID(), takeError).submit();
                } else {
                    // Another server is handing it over
                    activeAuctions.remove(auction);
                }
                return;
            }
            deliveryService.deliverAuction(target, auction).handle((delivered, error) -> {
                if (error != null) {
                    log.error("Failed to deliver auction {}", auction.getAuctionID(), error).submit();
                }
                if (error == null && Boolean.TRUE.equals(delivered)) {
                    auction.setState(to);
                    busy.remove(auction.getAuctionID());
                    next.run();
                    return null;
                }
                auctionRepository.move(auction, to, from).whenComplete((released, releaseError) -> {
                    if (releaseError != null || !released) {
                        log.error("Auction {} reached no one and could not be handed over again",
                                auction.getAuctionID(), releaseError).submit();
                    }
                    busy.remove(auction.getAuctionID());
                });
                return null;
            });
        }));
    }

}
