package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Clan energy: it drains over time, clans are warned when it runs low, and energy blocks top it up.
 */
public final class ClanEnergyFeature extends BaseFeature {

    @Inject
    ClanEnergyFeature(ClanEnergyListener clanEnergyListener) {
        listen(clanEnergyListener);
    }

}
