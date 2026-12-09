package me.mykindos.betterpvp.clans.auctionhouse;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The clan rules of the auction house, and delivery of sold items and proceeds to clans.
 */
@PluginAdapter("Shops")
public final class ClanAuctionsFeature extends BaseFeature {

    @Inject
    ClanAuctionsFeature(ClansAuctionListener auctionListener) {
        listen(auctionListener);
    }

}
