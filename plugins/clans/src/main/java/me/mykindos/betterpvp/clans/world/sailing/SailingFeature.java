package me.mykindos.betterpvp.clans.world.sailing;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Voyages: the ocean a crew sails across, and landfall at their destination.
 */
public final class SailingFeature extends BaseFeature {

    @Inject
    SailingFeature(Ocean ocean, VoyageService voyageService) {
        listen(ocean, voyageService);
    }

}
