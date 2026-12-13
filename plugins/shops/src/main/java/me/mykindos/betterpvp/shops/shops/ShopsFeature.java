package me.mykindos.betterpvp.shops.shops;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.shops.commands.ShopsCommand;
import me.mykindos.betterpvp.shops.shops.listeners.ShopListener;

/**
 * Buying and selling at shops, dynamic prices and the {@code /shops} admin command.
 */
public final class ShopsFeature extends BaseFeature {

    @Inject
    ShopsFeature(ShopListener shopListener, ShopsCommand shopsCommand) {
        listen(shopListener);
        command(shopsCommand);
    }

}
