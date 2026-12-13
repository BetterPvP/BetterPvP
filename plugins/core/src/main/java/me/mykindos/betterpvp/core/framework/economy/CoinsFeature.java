package me.mykindos.betterpvp.core.framework.economy;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Coins dropped on death and picked up again.
 */
public final class CoinsFeature extends BaseFeature {

    @Inject
    CoinsFeature(CoinDeathListener coinDeathListener, CoinPickupListener coinPickupListener) {
        listen(coinDeathListener, coinPickupListener);
    }
}
