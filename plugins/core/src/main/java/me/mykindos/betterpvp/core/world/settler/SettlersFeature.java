package me.mykindos.betterpvp.core.world.settler;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.world.settler.crew.CrewService;
import me.mykindos.betterpvp.core.world.settler.crew.CrewTallies;
import me.mykindos.betterpvp.core.world.settler.presence.SettlerPresence;

/**
 * Settlers: crews, their tallies and presence in the world.
 */
public final class SettlersFeature extends BaseFeature {

    @Inject
    SettlersFeature(CrewService crewService, CrewTallies crewTallies, SettlerPresence settlerPresence) {
        listen(crewService, crewTallies, settlerPresence);
    }
}
