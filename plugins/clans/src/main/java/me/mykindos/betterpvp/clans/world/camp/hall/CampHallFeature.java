package me.mykindos.betterpvp.clans.world.camp.hall;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The Great Hall's steward and the notices and morale pages it shows.
 */
public final class CampHallFeature extends BaseFeature {

    @Inject
    CampHallFeature(Steward steward, SettlerNotices settlerNotices, MoraleUpgradePages moraleUpgradePages) {
        // The morale pages register themselves with the upgrades when built
        listen(steward, settlerNotices);
    }

}
