package me.mykindos.betterpvp.champions.commands;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.champions.commands.admin.LegendsCommand;
import me.mykindos.betterpvp.champions.champions.commands.admin.RecoilCommand;
import me.mykindos.betterpvp.champions.champions.commands.admin.RunesCommand;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * Staff commands: {@code /champions}, legends and runes.
 */
public final class AdminFeature implements Feature {

    private final List<Command> commands;

    @Inject
    AdminFeature(ChampionsCommand championsCommand,
            LegendsCommand legendsCommand,
            RunesCommand runesCommand,
            RecoilCommand recoilCommand) {
        this.commands = List.of(championsCommand, legendsCommand, runesCommand, recoilCommand);
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

}
