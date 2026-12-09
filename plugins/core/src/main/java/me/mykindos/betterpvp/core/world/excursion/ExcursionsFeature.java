package me.mykindos.betterpvp.core.world.excursion;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Excursions: sending players to a server for a trip, such as a dungeon, and bringing them back.
 */
public final class ExcursionsFeature extends BaseFeature {

    @Inject
    ExcursionsFeature(NetworkExcursions excursions) {
        listen(excursions);
    }
}
