package me.mykindos.betterpvp.clans.world.sailing;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;

/**
 * Voyages: the ocean a crew sails across, and landfall at their destination. It runs where ships dock. A dungeon or
 * event server has no dock, so a spare ocean there would never be sailed.
 */
@RunsOn({ServerRole.SPAWN, ServerRole.RESOURCE, ServerRole.CAMP})
public final class SailingFeature extends BaseFeature {

    @Inject
    SailingFeature(Ocean ocean, VoyageService voyageService) {
        listen(ocean, voyageService);
    }

}
