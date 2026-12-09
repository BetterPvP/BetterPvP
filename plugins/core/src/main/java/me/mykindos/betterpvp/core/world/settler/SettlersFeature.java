package me.mykindos.betterpvp.core.world.settler;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.world.settler.crew.CrewService;
import me.mykindos.betterpvp.core.world.settler.crew.CrewTallies;
import me.mykindos.betterpvp.core.world.settler.morale.MoraleEngine;
import me.mykindos.betterpvp.core.world.settler.presence.SettlerPresence;
import me.mykindos.betterpvp.core.world.settler.wage.Payroll;

/**
 * Settlers: crews, their tallies, morale, presence in the world and wages.
 */
public final class SettlersFeature extends BaseFeature {

    @Inject
    SettlersFeature(CrewService crewService, CrewTallies crewTallies, MoraleEngine moraleEngine,
                    SettlerPresence settlerPresence, Payroll payroll) {
        listen(crewService, crewTallies, settlerPresence);
        tick(moraleEngine, payroll);
    }
}
