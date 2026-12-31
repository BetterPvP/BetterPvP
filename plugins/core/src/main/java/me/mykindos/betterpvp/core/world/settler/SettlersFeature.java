package me.mykindos.betterpvp.core.world.settler;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.world.settler.crew.CrewService;
import me.mykindos.betterpvp.core.world.settler.presence.SettlerFactory;
import me.mykindos.betterpvp.core.world.settler.presence.SettlerPresence;
import me.mykindos.betterpvp.core.world.settler.presence.SettlerRelations;

/**
 * Settlers: crews and presence in the world.
 */
public final class SettlersFeature extends BaseFeature {

    @Inject
    SettlersFeature(CrewService crewService, SettlerPresence settlerPresence, SettlerRelations settlerRelations,
                    SettlerFactory settlerFactory) {
        settlerFactory.installTools();
        listen(crewService, settlerPresence, settlerRelations);
    }
}
