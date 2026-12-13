package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * What players may do in claimed land: building, moving, combat, deaths and smart blocks.
 */
public final class ClaimsFeature extends BaseFeature {

    @Inject
    ClaimsFeature(ClansWorldListener clansWorldListener, TerritoryProtectionListener territoryProtectionListener,
                  ClanWorldEnvironmentListener clanWorldEnvironmentListener,
                  ClansMovementListener clansMovementListener, ClansCombatListener clansCombatListener,
                  ClansDeathListener clansDeathListener, ClansSmartBlockListener clansSmartBlockListener) {
        listen(clansWorldListener, territoryProtectionListener, clanWorldEnvironmentListener,
                clansMovementListener, clansCombatListener, clansDeathListener, clansSmartBlockListener);
    }

}
