package me.mykindos.betterpvp.shops;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionHouseFeature;
import me.mykindos.betterpvp.shops.npc.ShopkeeperNpcFeature;
import me.mykindos.betterpvp.shops.shops.ShopsFeature;

/**
 * The features of the Shops plugin. Each one is built only on servers it runs on.
 */
@Module
interface ShopsModule {

    @Binds
    @IntoMap
    @ClassKey(ShopsFeature.class)
    Feature shops(ShopsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(AuctionHouseFeature.class)
    Feature auctionHouse(AuctionHouseFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ShopkeeperNpcFeature.class)
    Feature shopkeeperNpcs(ShopkeeperNpcFeature feature);

}
