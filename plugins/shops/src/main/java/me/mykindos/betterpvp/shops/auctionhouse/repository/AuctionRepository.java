package me.mykindos.betterpvp.shops.auctionhouse.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import io.papermc.paper.datacomponent.DataComponentTypes;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.repository.IRepository;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.shops.auctionhouse.Auction;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionTransaction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.inventory.ItemStack;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENTS;
import static me.mykindos.betterpvp.shops.database.jooq.Tables.AUCTIONS;
import static me.mykindos.betterpvp.shops.database.jooq.Tables.AUCTION_TRANSACTION_HISTORY;

@Singleton
@CustomLog
public class AuctionRepository implements IRepository<Auction> {

    /** Whether the seller has been paid. The generated table classes do not have this column yet. */
    private static final Field<Boolean> PROCEEDS_PAID = DSL.field(DSL.name("auctions", "proceeds_paid"), SQLDataType.BOOLEAN);

    private final Database database;
    private final ItemFactory itemFactory;

    @Inject
    AuctionRepository(Database database, ItemFactory itemFactory) {
        this.database = database;
        this.itemFactory = itemFactory;
    }

    @Override
    public List<Auction> getAll() {
        List<Auction> auctions = new ArrayList<>();

        try {
            DSLContext ctx = database.getDslContext();

            // An empty select lists only the columns the generated classes know, so the newer column is named here
            var results = ctx.select(AUCTIONS.fields())
                    .select(PROCEEDS_PAID)
                    .select(CLIENTS.fields())
                    .select(AUCTION_TRANSACTION_HISTORY.fields())
                    .select(CLIENTS.as("buyer_clients").fields())
                    .from(AUCTIONS)
                    .innerJoin(CLIENTS)
                    .on(AUCTIONS.CLIENT.eq(CLIENTS.ID))
                    .leftJoin(AUCTION_TRANSACTION_HISTORY)
                    .on(AUCTIONS.ID.eq(AUCTION_TRANSACTION_HISTORY.AUCTION_ID))
                    .leftJoin(CLIENTS.as("buyer_clients"))
                    .on(AUCTION_TRANSACTION_HISTORY.BUYER.eq(CLIENTS.as("buyer_clients").ID))
                    .where(AUCTIONS.REALM.eq(Core.getCurrentRealm().getId()))
                    .fetch();

            for (var result : results) {
                boolean delivered = result.get(AUCTIONS.DELIVERED);
                final boolean proceedsPaid = result.get(PROCEEDS_PAID);
                // A delivered sale stays on the books until its seller is paid
                if (delivered && proceedsPaid) continue;

                Long auctionID = result.get(AUCTIONS.ID);
                UUID seller = UUID.fromString(result.get(CLIENTS.UUID));
                ItemStack item = ItemStack.deserializeBytes(Base64.getDecoder().decode(result.get(AUCTIONS.ITEM)));
                int sellPrice = result.get(AUCTIONS.PRICE);
                long expiry = result.get(AUCTIONS.EXPIRY);
                boolean sold = result.get(AUCTIONS.SOLD);
                boolean cancelled = result.get(AUCTIONS.CANCELLED);

                Auction auction = new Auction(auctionID, seller, item);
                auction.setSellPrice(sellPrice);
                auction.setExpiryTime(expiry);
                auction.setSold(sold);
                auction.setCancelled(cancelled);
                auction.setDelivered(delivered);
                auction.setProceedsPaid(proceedsPaid);
                // A sale is paid out and handed over only after its buyer's payment posted
                auction.setPaymentPosted(sold && (proceedsPaid || delivered));

                String buyer = result.get(CLIENTS.as("buyer_clients").UUID);
                if (buyer != null) {
                    UUID buyerUUID = UUID.fromString(buyer);
                    auction.setTransaction(new AuctionTransaction(auctionID, buyerUUID));
                }

                auctions.add(auction);
            }

            return auctions;
        } catch (Exception ex) {
            log.error("Failed to load active auctions", ex).submit();
        }

        return auctions;
    }

    @Override
    public void save(Auction auction) {
        ItemStack itemStack = auction.getItemStack().clone();

        final Optional<ItemInstance> instanceOpt = itemFactory.fromItemStack(itemStack);
        final Component name;
        if (instanceOpt.isPresent()) {
            final ItemInstance instance = instanceOpt.get();
            name = instance.getBaseItem().getItemNameRenderer().createName(instance);
        } else {
            if (itemStack.getItemMeta().hasDisplayName()) {
                name = Objects.requireNonNull(itemStack.getItemMeta().displayName());
            } else {
                name = Objects.requireNonNullElse(itemStack.getData(DataComponentTypes.ITEM_NAME),
                        Component.translatable(itemStack.getType().translationKey()));
            }
        }

        database.getAsyncDslContext().executeAsyncVoid(ctx -> {
            ctx.insertInto(AUCTIONS)
                    .set(AUCTIONS.ID, auction.getAuctionID())
                    .set(AUCTIONS.REALM, Core.getCurrentRealm().getId())
                    .set(AUCTIONS.CLIENT, ctx.select(CLIENTS.ID).from(CLIENTS).where(CLIENTS.UUID.eq(auction.getSeller().toString())))
                    .set(AUCTIONS.ITEM_NAME, PlainTextComponentSerializer.plainText().serialize(name))
                    .set(AUCTIONS.ITEM, Base64.getEncoder().encodeToString(itemStack.serializeAsBytes()))
                    .set(AUCTIONS.PRICE, auction.getSellPrice())
                    .set(AUCTIONS.EXPIRY, auction.getExpiryTime())
                    .set(AUCTIONS.SOLD, auction.isSold())
                    .set(AUCTIONS.CANCELLED, auction.isCancelled())
                    .set(AUCTIONS.DELIVERED, false)
                    .execute();
        }).exceptionally(throwable -> {
            log.error("Failed to save auction to database", throwable).submit();
            return null;
        });
    }

    /**
     * Marks the auction sold to {@code buyer} if it is still open, so a buy and a cancel on any server cannot both win
     * it. The buyer is written with the claim, so a purchase a restart interrupts can still be finished for them.
     *
     * @return whether this call is the one that took it, false when it was sold, cancelled or unreachable
     */
    public CompletableFuture<Boolean> claimSale(Auction auction, UUID buyer) {
        return database.getAsyncDslContext().executeAsync(ctx -> ctx.transactionResult(config -> {
            final DSLContext tx = DSL.using(config);
            // The seller is owed from the claim, but paid only once the buyer's payment is seen to post
            if (!claim(tx, auction, AUCTIONS.SOLD, false)) {
                return false;
            }
            final var buyerId = tx.select(CLIENTS.ID).from(CLIENTS).where(CLIENTS.UUID.eq(buyer.toString()));
            final long now = Instant.now().toEpochMilli();
            tx.insertInto(AUCTION_TRANSACTION_HISTORY)
                    .set(AUCTION_TRANSACTION_HISTORY.AUCTION_ID, auction.getAuctionID())
                    .set(AUCTION_TRANSACTION_HISTORY.BUYER, buyerId)
                    .set(AUCTION_TRANSACTION_HISTORY.TIME_SOLD, now)
                    .onConflict(AUCTION_TRANSACTION_HISTORY.AUCTION_ID).doUpdate()
                    .set(AUCTION_TRANSACTION_HISTORY.BUYER, buyerId)
                    .set(AUCTION_TRANSACTION_HISTORY.TIME_SOLD, now)
                    .execute();
            return true;
        })).exceptionally(throwable -> {
            log.error("Failed to claim auction {}", auction.getAuctionID(), throwable).submit();
            return false;
        });
    }

    /** Marks the auction cancelled if it is still open, the counterpart of {@link #claimSale}. */
    public CompletableFuture<Boolean> claimCancel(Auction auction) {
        return database.getAsyncDslContext().executeAsync(ctx -> claim(ctx, auction, AUCTIONS.CANCELLED, true))
                .exceptionally(throwable -> {
                    log.error("Failed to claim auction {}", auction.getAuctionID(), throwable).submit();
                    return false;
                });
    }

    /** Opens a sale claimed by {@link #claimSale} again, and forgets its buyer, for a payment that did not land. */
    public CompletableFuture<Void> releaseSale(Auction auction) {
        return database.getAsyncDslContext().executeAsyncVoid(ctx -> ctx.transaction(config -> {
            final DSLContext tx = DSL.using(config);
            final int released = tx.update(AUCTIONS)
                    .set(AUCTIONS.SOLD, false)
                    .set(PROCEEDS_PAID, true)
                    .where(AUCTIONS.ID.eq(auction.getAuctionID()))
                    .and(AUCTIONS.SOLD.isTrue())
                    .and(AUCTIONS.DELIVERED.isFalse())
                    .execute();
            if (released == 1) {
                tx.deleteFrom(AUCTION_TRANSACTION_HISTORY)
                        .where(AUCTION_TRANSACTION_HISTORY.AUCTION_ID.eq(auction.getAuctionID()))
                        .execute();
            }
        })).exceptionally(throwable -> {
            log.error("Failed to reopen auction {} after its payment failed", auction.getAuctionID(), throwable).submit();
            return null;
        });
    }

    private static boolean claim(DSLContext ctx, Auction auction, TableField<?, Boolean> state, boolean proceedsPaid) {
        return ctx.update(AUCTIONS)
                .set(state, true)
                .set(PROCEEDS_PAID, proceedsPaid)
                .where(AUCTIONS.ID.eq(auction.getAuctionID()))
                .and(AUCTIONS.SOLD.isFalse())
                .and(AUCTIONS.CANCELLED.isFalse())
                .and(AUCTIONS.DELIVERED.isFalse())
                .execute() == 1;
    }

    /**
     * Takes the delivery of the auction's item, so of every server that holds the listing only one hands it over.
     *
     * @return whether this call took it, false when it was delivered already; fails when the database is unreachable
     */
    public CompletableFuture<Boolean> claimDelivery(Auction auction) {
        return database.getAsyncDslContext().executeAsync(ctx -> ctx.update(AUCTIONS)
                .set(AUCTIONS.DELIVERED, true)
                .where(AUCTIONS.ID.eq(auction.getAuctionID()))
                .and(AUCTIONS.DELIVERED.isFalse())
                .execute() == 1);
    }

    /** Gives back a delivery taken by {@link #claimDelivery} whose item did not reach anyone. */
    public CompletableFuture<Void> releaseDelivery(Auction auction) {
        return database.getAsyncDslContext().executeAsyncVoid(ctx -> ctx.update(AUCTIONS)
                .set(AUCTIONS.DELIVERED, false)
                .where(AUCTIONS.ID.eq(auction.getAuctionID()))
                .execute()).exceptionally(throwable -> {
            log.error("Failed to release the delivery of auction {}", auction.getAuctionID(), throwable).submit();
            return null;
        });
    }

    /** Marks the seller as paid, so the auction house stops paying them again. */
    public void setProceedsPaid(Auction auction) {
        database.getAsyncDslContext().executeAsyncVoid(ctx -> ctx.update(AUCTIONS)
                .set(PROCEEDS_PAID, true)
                .where(AUCTIONS.ID.eq(auction.getAuctionID()))
                .execute()).exceptionally(throwable -> {
            log.error("Failed to mark auction {} proceeds as paid", auction.getAuctionID(), throwable).submit();
            return null;
        });
    }
}
