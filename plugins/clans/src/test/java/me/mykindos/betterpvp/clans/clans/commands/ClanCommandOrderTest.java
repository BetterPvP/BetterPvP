package me.mykindos.betterpvp.clans.clans.commands;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.ICommand;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@code /clan} lists its sub-commands by name. Guice attached them in classpath scan order, which was never stable,
 * so help and tab completion now keep one order between boots whatever order the set hands them over in.
 */
class ClanCommandOrderTest {

    @Test
    void subCommandsAreSortedByName() {
        final Set<ClanSubCommand> given = new LinkedHashSet<>();
        for (String name : List.of("territory", "ally", "home", "bank", "kick")) {
            final ClanSubCommand subCommand = mock(ClanSubCommand.class);
            when(subCommand.getName()).thenReturn(name);
            given.add(subCommand);
        }

        final ClanCommand command = new ClanCommand(mock(Clans.class), mock(ClanManager.class),
                mock(ClientManager.class), given);

        assertEquals(List.of("ally", "bank", "home", "kick", "territory"),
                command.getSubCommands().stream().map(ICommand::getName).toList());
    }

}
