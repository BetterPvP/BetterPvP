package me.mykindos.betterpvp.clans.commands.commands;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * {@code /clans}, for staff: {@code /clans reload} re-reads Clans' config, commands, tips and vault restrictions.
 */
public final class ClansAdminFeature extends BaseFeature {

    @Inject
    ClansAdminFeature(ClansCommand clans) {
        command(clans);
    }

}
