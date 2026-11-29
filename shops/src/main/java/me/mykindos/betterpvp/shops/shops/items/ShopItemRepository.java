package me.mykindos.betterpvp.shops.shops.items;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.components.shops.IShopItem;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.shops.shops.items.data.PolynomialData;
import org.jooq.Query;
import org.jooq.impl.DSL;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static me.mykindos.betterpvp.shops.database.jooq.Tables.*;

@Singleton
@CustomLog
public class ShopItemRepository {

    private final Database database;

    @Inject
    public ShopItemRepository(Database database) {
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
        }).exceptionally(ex -> {
            log.error("Failed to load shop items", ex).submit();
            return Map.of();
        });

    }

    public void updateStock(List<DynamicShopItem> dynamicShopItems) {
        database.getAsyncDslContext().executeAsyncVoid(ctx -> {
            List<Query> queries = new ArrayList<>();

            for (DynamicShopItem dynamicShopItem : dynamicShopItems) {
                queries.add(ctx.update(SHOPITEMS_DYNAMIC_PRICING)
                        .set(SHOPITEMS_DYNAMIC_PRICING.CURRENT_STOCK, dynamicShopItem.getCurrentStock())
                        .where(SHOPITEMS_DYNAMIC_PRICING.SHOP_ITEM_ID.eq(dynamicShopItem.getId()))
                        .and(SHOPITEMS_DYNAMIC_PRICING.REALM.eq(Core.getCurrentRealm().getServer().getId())));
            }

            ctx.batch(queries).execute();
        }).exceptionally(ex -> {
            log.error("Failed to update stock for dynamic shop items", ex).submit();
            return null;
        });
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
