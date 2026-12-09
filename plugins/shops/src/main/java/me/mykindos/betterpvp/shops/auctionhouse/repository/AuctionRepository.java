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
import me.mykindos.betterpvp.shops.auctionhouse.AuctionState;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionTransaction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.inventory.ItemStack;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;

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

            var results = ctx.select(AUCTIONS.fields())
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
                    .and(AUCTIONS.STATE.notIn(AuctionState.SETTLED.name(), AuctionState.RETURNED.name()))
                    .fetch();

            for (var result : results) {
                Long auctionID = result.get(AUCTIONS.ID);
                UUID seller = UUID.fromString(result.get(CLIENTS.UUID));
                ItemStack item = ItemStack.deserializeBytes(Base64.getDecoder().decode(result.get(AUCTIONS.ITEM)));
                int sellPrice = result.get(AUCTIONS.PRICE);
                long expiry = result.get(AUCTIONS.EXPIRY);

                Auction auction = new Auction(auctionID, seller, item);
                auction.setSellPrice(sellPrice);
                auction.setExpiryTime(expiry);
                auction.setState(AuctionState.valueOf(result.get(AUCTIONS.STATE)));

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
                    .set(AUCTIONS.STATE, auction.getState().name())
                    .execute();
        }).exceptionally(throwable -> {
            log.error("Failed to save auction to database", throwable).submit();
            return null;
        });
    }

    /**
     * Moves the auction from LISTED to CLAIMED for {@code buyer}, so a buy and a cancel on any server cannot both win
     * it. The buyer is written with the claim, so a purchase a restart interrupts can still be finished for them.
     *
     * @return whether this call is the one that took it, false when it was not listed or the database is unreachable
     */
    public CompletableFuture<Boolean> claimSale(Auction auction, UUID buyer) {
        return database.getAsyncDslContext().executeAsync(ctx -> ctx.transactionResult(config -> {
            final DSLContext tx = DSL.using(config);
            if (!move(tx, auction, AuctionState.LISTED, AuctionState.CLAIMED)) {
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

    /** Moves a sale back from CLAIMED to LISTED, and forgets its buyer, for a payment that did not land. */
    public CompletableFuture<Boolean> releaseSale(Auction auction) {
        return database.getAsyncDslContext().executeAsync(ctx -> ctx.transactionResult(config -> {
            final DSLContext tx = DSL.using(config);
            if (!move(tx, auction, AuctionState.CLAIMED, AuctionState.LISTED)) {
                return false;
            }
            tx.deleteFrom(AUCTION_TRANSACTION_HISTORY)
                    .where(AUCTION_TRANSACTION_HISTORY.AUCTION_ID.eq(auction.getAuctionID()))
                    .execute();
            return true;
        })).exceptionally(throwable -> {
            log.error("Failed to reopen auction {} after its payment failed", auction.getAuctionID(), throwable).submit();
            return false;
        });
    }

    /**
     * Moves the auction from {@code from} to {@code to}, if it is still in {@code from}.
     *
     * @return whether this call moved it. Fails when the database is unreachable
     */
    public CompletableFuture<Boolean> move(Auction auction, AuctionState from, AuctionState to) {
        return database.getAsyncDslContext().executeAsync(ctx -> move(ctx, auction, from, to));
    }

    private static boolean move(DSLContext ctx, Auction auction, AuctionState from, AuctionState to) {
        return ctx.update(AUCTIONS)
                .set(AUCTIONS.STATE, to.name())
                .where(AUCTIONS.ID.eq(auction.getAuctionID()))
                .and(AUCTIONS.STATE.eq(from.name()))
                .execute() == 1;
    }
}
