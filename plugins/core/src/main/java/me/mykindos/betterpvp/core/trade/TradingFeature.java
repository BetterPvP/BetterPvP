package me.mykindos.betterpvp.core.trade;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Keeping live trades ticking, and ending a trade when a player leaves or dies or the plugin stops.
 */
public final class TradingFeature extends BaseFeature {

    @Inject
    TradingFeature(TradeListener tradeListener) {
        listen(tradeListener);
    }
}
