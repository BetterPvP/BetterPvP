package me.mykindos.betterpvp.clans.commands.commands;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * {@code /clans}, for staff: {@code /clans reload} re-reads Clans' config, commands, tips and vault restrictions.
 */
public final class ClansAdminFeature implements Feature {

    private final List<Command> commands;

    @Inject
    ClansAdminFeature(ClansCommand clans) {
        this.commands = List.of(clans);
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

}
