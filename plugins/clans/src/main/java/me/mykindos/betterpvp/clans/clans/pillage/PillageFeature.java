package me.mykindos.betterpvp.clans.clans.pillage;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Pillages: the fight itself, its boss bar, and the stats it records.
 */
public final class PillageFeature extends BaseFeature {

    @Inject
    PillageFeature(PillageListener pillageListener,
                   PillageBossBarListener pillageBossBarListener,
                   PillageStatsListener pillageStatsListener) {
        listen(pillageListener, pillageBossBarListener, pillageStatsListener);
    }

}
