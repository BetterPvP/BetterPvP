package me.mykindos.betterpvp.champions.commands;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.champions.commands.admin.LegendsCommand;
import me.mykindos.betterpvp.champions.champions.commands.admin.RunesCommand;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Staff commands: {@code /champions}, legends and runes.
 */
public final class AdminFeature extends BaseFeature {

    @Inject
    AdminFeature(ChampionsCommand championsCommand,
            LegendsCommand legendsCommand,
            RunesCommand runesCommand) {
        command(championsCommand, legendsCommand, runesCommand);
    }

}
