package me.mykindos.betterpvp.shops;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionManager;
import me.mykindos.betterpvp.shops.shops.ShopManager;

import java.util.Map;

/**
 * Everything the Shops plugin builds. The methods below are what other plugins may use from Shops.
 */
@Singleton
@Component(dependencies = CoreServices.class, modules = ShopsModule.class)
public interface ShopsComponent {

    Map<Class<?>, Provider<Feature>> features();

    AuctionManager auctionManager();

    ShopManager shopManager();

    @Component.Factory
    interface Factory {
        ShopsComponent create(@BindsInstance Shops plugin, CoreServices core);
    }

}
