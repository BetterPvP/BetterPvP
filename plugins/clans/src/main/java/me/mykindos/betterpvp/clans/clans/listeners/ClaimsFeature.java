package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * What players may do in claimed land: building, moving, combat, deaths and smart blocks.
 */
public final class ClaimsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClaimsFeature(ClansWorldListener clansWorldListener, TerritoryProtectionListener territoryProtectionListener,
                  ClanWorldEnvironmentListener clanWorldEnvironmentListener,
                  ClansMovementListener clansMovementListener, ClansCombatListener clansCombatListener,
                  ClansDeathListener clansDeathListener, ClansSmartBlockListener clansSmartBlockListener) {
        this.listeners = List.of(clansWorldListener, territoryProtectionListener, clanWorldEnvironmentListener,
                clansMovementListener, clansCombatListener, clansDeathListener, clansSmartBlockListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
