package me.mykindos.betterpvp.shops.shops.items;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.components.shops.IShopItem;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.shops.shops.items.data.PolynomialData;
import org.jooq.Field;
import org.jooq.Query;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static me.mykindos.betterpvp.shops.database.jooq.Tables.*;

@Singleton
@CustomLog
public class ShopItemRepository {

    private static final Field<Long> STOCK_DRIFTED_TIME = DSL.field(DSL.name("stock_drifted_time"), SQLDataType.BIGINT);

    private final Database database;

    @Inject
    ShopItemRepository(Database database) {
        this.database = database;
    }

    public CompletableFuture<Map<String, List<IShopItem>>> getAllShopItems() {

        return database.getAsyncDslContext().executeAsync(ctx -> {
            Map<String, List<IShopItem>> shopItems = new HashMap<>();
            var shopItemRecords = ctx.selectFrom(SHOPITEMS).fetch();

            for (var record : shopItemRecords) {
                int id = record.get(SHOPITEMS.ID);
                String shopKeeper = record.get(SHOPITEMS.SHOPKEEPER);
                String itemKey = record.get(SHOPITEMS.ITEM_KEY);
                int order = record.get(SHOPITEMS.ORDER);
                int buyPrice = record.get(SHOPITEMS.BUY_PRICE);
                int sellPrice = record.get(SHOPITEMS.SELL_PRICE);

                if (!shopItems.containsKey(shopKeeper)) {
                    shopItems.put(shopKeeper, new ArrayList<>());
                }

                ShopItem shopItem;

                // Fetch dynamic pricing
                var dynamicPricingRecord = ctx.selectFrom(SHOPITEMS_DYNAMIC_PRICING)
                        .where(SHOPITEMS_DYNAMIC_PRICING.SHOP_ITEM_ID.eq(id))
                        .and(SHOPITEMS_DYNAMIC_PRICING.REALM.eq(Core.getCurrentRealm().getServer().getId()))
                        .fetchOne();

                if (dynamicPricingRecord != null) {
                    int minSellPrice = dynamicPricingRecord.get(SHOPITEMS_DYNAMIC_PRICING.MIN_SELL_PRICE);
                    int baseSellPrice = dynamicPricingRecord.get(SHOPITEMS_DYNAMIC_PRICING.BASE_SELL_PRICE);
                    int maxSellPrice = dynamicPricingRecord.get(SHOPITEMS_DYNAMIC_PRICING.MAX_SELL_PRICE);
                    int minBuyPrice = dynamicPricingRecord.get(SHOPITEMS_DYNAMIC_PRICING.MIN_BUY_PRICE);
                    int baseBuyPrice = dynamicPricingRecord.get(SHOPITEMS_DYNAMIC_PRICING.BASE_BUY_PRICE);
                    int maxBuyPrice = dynamicPricingRecord.get(SHOPITEMS_DYNAMIC_PRICING.MAX_BUY_PRICE);
                    int baseStock = dynamicPricingRecord.get(SHOPITEMS_DYNAMIC_PRICING.BASE_STOCK);
                    int maxStock = dynamicPricingRecord.get(SHOPITEMS_DYNAMIC_PRICING.MAX_STOCK);
                    int currentStock = dynamicPricingRecord.get(SHOPITEMS_DYNAMIC_PRICING.CURRENT_STOCK);

                    PolynomialData polynomialData = new PolynomialData(
                            minBuyPrice, baseBuyPrice, maxBuyPrice,
                            minSellPrice, baseSellPrice, maxSellPrice,
                            maxStock, baseStock, currentStock
                    );
                    shopItem = new DynamicShopItem(id, shopKeeper, itemKey, order, polynomialData);
                } else {
                    shopItem = new NormalShopItem(id, shopKeeper, itemKey, order, buyPrice, sellPrice);
                }

                // Fetch item flags
                var itemFlagRecords = ctx.selectFrom(SHOPITEMS_FLAGS)
                        .where(SHOPITEMS_FLAGS.SHOP_ITEM_ID.eq(id))
                        .fetch();

                for (var flagRecord : itemFlagRecords) {
                    String key = flagRecord.get(SHOPITEMS_FLAGS.PERSISTENT_KEY);
                    String value = flagRecord.get(SHOPITEMS_FLAGS.PERSISTENT_VALUE);
                    shopItem.getItemFlags().put(key, value);
                }

                shopItems.get(shopKeeper).add(shopItem);
            }

            return shopItems;
        }).whenComplete((items, ex) -> {
            if (ex != null) {
                log.error("Failed to load shop items", ex).submit();
            }
        });

    }

    /**
     * Adds what each item's stock changed on this server to the stock every server of the realm shares, and takes
     * the shared stock back, so each server sees what the others sold and bought.
     */
    public void updateStock(List<DynamicShopItem> dynamicShopItems) {
        for (DynamicShopItem item : dynamicShopItems) {
            final int change = item.takeUnsaved();
            database.getAsyncDslContext().executeAsync(ctx -> ctx.update(SHOPITEMS_DYNAMIC_PRICING)
                    .set(SHOPITEMS_DYNAMIC_PRICING.CURRENT_STOCK, DSL.greatest(DSL.inline(0),
                            DSL.least(SHOPITEMS_DYNAMIC_PRICING.MAX_STOCK, SHOPITEMS_DYNAMIC_PRICING.CURRENT_STOCK.plus(change))))
                    .where(SHOPITEMS_DYNAMIC_PRICING.SHOP_ITEM_ID.eq(item.getId()))
                    .and(SHOPITEMS_DYNAMIC_PRICING.REALM.eq(Core.getCurrentRealm().getServer().getId()))
                    .returning(SHOPITEMS_DYNAMIC_PRICING.CURRENT_STOCK)
                    .fetchOptional(SHOPITEMS_DYNAMIC_PRICING.CURRENT_STOCK))
                    .whenComplete((saved, ex) -> {
                        if (ex != null) {
                            item.giveBackUnsaved(change);
                            log.error("Failed to update stock for dynamic shop item {}", item.getId(), ex).submit();
                        } else {
                            saved.ifPresent(item::loadStock);
                        }
                    });
        }
    }

    /**
     * Moves each item's shared stock a fifteenth of its base stock toward the base, unless another server of the realm
     * already did within {@code periodMillis}, and answers the stock it left on each item it moved, by item id.
     */
    public CompletableFuture<Map<Integer, Integer>> driftStock(long nowMillis, long periodMillis) {
        final var table = SHOPITEMS_DYNAMIC_PRICING;
        final var step = table.BASE_STOCK.div(15);
        return database.getAsyncDslContext().executeAsync(ctx -> ctx.update(table)
                .set(table.CURRENT_STOCK, DSL.when(table.CURRENT_STOCK.lt(table.BASE_STOCK),
                                DSL.least(table.MAX_STOCK, table.CURRENT_STOCK.plus(step)))
                        .when(table.CURRENT_STOCK.gt(table.BASE_STOCK), table.CURRENT_STOCK.minus(step))
                        .otherwise(table.CURRENT_STOCK))
                .set(STOCK_DRIFTED_TIME, nowMillis)
                .where(table.REALM.eq(Core.getCurrentRealm().getServer().getId()))
                .and(STOCK_DRIFTED_TIME.le(nowMillis - periodMillis))
                .returning(table.SHOP_ITEM_ID, table.CURRENT_STOCK)
                .fetch()
                .intoMap(table.SHOP_ITEM_ID, table.CURRENT_STOCK));
    }

    public void copyTemplatedDynamicPrices() {
        database.getAsyncDslContext().executeAsyncVoid(ctx -> {
            ctx.insertInto(SHOPITEMS_DYNAMIC_PRICING)
                    .columns(
                            SHOPITEMS_DYNAMIC_PRICING.SHOP_ITEM_ID,
                            SHOPITEMS_DYNAMIC_PRICING.REALM,
                            SHOPITEMS_DYNAMIC_PRICING.MIN_SELL_PRICE,
                            SHOPITEMS_DYNAMIC_PRICING.BASE_SELL_PRICE,
                            SHOPITEMS_DYNAMIC_PRICING.MAX_SELL_PRICE,
                            SHOPITEMS_DYNAMIC_PRICING.MIN_BUY_PRICE,
                            SHOPITEMS_DYNAMIC_PRICING.BASE_BUY_PRICE,
                            SHOPITEMS_DYNAMIC_PRICING.MAX_BUY_PRICE,
                            SHOPITEMS_DYNAMIC_PRICING.BASE_STOCK,
                            SHOPITEMS_DYNAMIC_PRICING.MAX_STOCK,
                            SHOPITEMS_DYNAMIC_PRICING.CURRENT_STOCK
                    )
                    .select(ctx.select(
                                            SHOPITEMS_DYNAMIC_PRICING.SHOP_ITEM_ID,
                                            DSL.val(Core.getCurrentRealm().getServer().getId()),
                                            SHOPITEMS_DYNAMIC_PRICING.MIN_SELL_PRICE,
                                            SHOPITEMS_DYNAMIC_PRICING.BASE_SELL_PRICE,
                                            SHOPITEMS_DYNAMIC_PRICING.MAX_SELL_PRICE,
                                            SHOPITEMS_DYNAMIC_PRICING.MIN_BUY_PRICE,
                                            SHOPITEMS_DYNAMIC_PRICING.BASE_BUY_PRICE,
                                            SHOPITEMS_DYNAMIC_PRICING.MAX_BUY_PRICE,
                                            SHOPITEMS_DYNAMIC_PRICING.BASE_STOCK,
                                            SHOPITEMS_DYNAMIC_PRICING.MAX_STOCK,
                                            SHOPITEMS_DYNAMIC_PRICING.CURRENT_STOCK
                                    )
                                    .from(SHOPITEMS_DYNAMIC_PRICING)
                                    .where(SHOPITEMS_DYNAMIC_PRICING.REALM.eq(0))
                    )
                    .onConflict(SHOPITEMS_DYNAMIC_PRICING.SHOP_ITEM_ID, SHOPITEMS_DYNAMIC_PRICING.REALM)
                    .doNothing()
                    .execute();
        }).exceptionally(ex -> {
            log.error("Failed to copy templated dynamic prices", ex).submit();
            return null;
        }).join();
    }

}
