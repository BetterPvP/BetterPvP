package me.mykindos.betterpvp.core.world.settler;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.world.settler.crew.CrewService;
import me.mykindos.betterpvp.core.world.settler.crew.CrewTallies;
import me.mykindos.betterpvp.core.world.settler.morale.MoraleEngine;
import me.mykindos.betterpvp.core.world.settler.presence.SettlerPresence;
import me.mykindos.betterpvp.core.world.settler.wage.Payroll;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Settlers: crews, their tallies, morale, presence in the world and wages.
 */
public final class SettlersFeature implements Feature {

    private final CrewService crewService;
    private final CrewTallies crewTallies;
    private final MoraleEngine moraleEngine;
    private final SettlerPresence settlerPresence;
    private final Payroll payroll;

    @Inject
    SettlersFeature(CrewService crewService, CrewTallies crewTallies, MoraleEngine moraleEngine,
                    SettlerPresence settlerPresence, Payroll payroll) {
        this.crewService = crewService;
        this.crewTallies = crewTallies;
        this.moraleEngine = moraleEngine;
        this.settlerPresence = settlerPresence;
        this.payroll = payroll;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(crewService, crewTallies, settlerPresence);
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(moraleEngine, payroll);
    }
}
