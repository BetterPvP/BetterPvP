package me.mykindos.betterpvp.shops;

import me.mykindos.betterpvp.shops.auctionhouse.AuctionManager;
import me.mykindos.betterpvp.shops.shops.ShopManager;

/**
 * The Shops services other plugins may use. A plugin's Dagger component takes this rather than {@link ShopsComponent},
 * because Dagger won't let one singleton component depend on another.
 */
public interface ShopsServices {

    AuctionManager auctionManager();

    ShopManager shopManager();

}
