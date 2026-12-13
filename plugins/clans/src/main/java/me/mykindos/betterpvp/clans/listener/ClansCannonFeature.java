package me.mykindos.betterpvp.clans.listener;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * A cannon tagged to a clan can only be placed, aimed, loaded, fired or boarded by that clan's members. Built only
 * where ModelEngine, which draws the cannons, is installed.
 */
@PluginAdapter("ModelEngine")
public final class ClansCannonFeature extends BaseFeature {

    @Inject
    ClansCannonFeature(ClansCannonListener cannons) {
        listen(cannons);
    }

}
