package me.mykindos.betterpvp.core.command;

import me.mykindos.betterpvp.core.client.Client;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * The arguments a command receives once its name and any sub-command name are taken off.
 */
class CommandManagerArgumentsTest {

    private final CommandManager commands = new CommandManager();
    private final Named clan = new Named("clan");
    private final Named create = new Named("create");
    private final Annotated legacy = new Annotated();

    CommandManagerArgumentsTest() {
        clan.getAliases().add("c");
        clan.getSubCommands().add(create);
        clan.getSubCommands().add(legacy);
        commands.addObject("clan", clan);
    }

    @Test
    @DisplayName("A sub-command passed to its parent's constructor doesn't get its own name as the first argument")
    void aSubCommandWithoutTheAnnotationLosesItsName() {
        final String[] args = {"create", "Wolves"};
        final ICommand resolved = commands.getCommand("clan", args).orElseThrow();

        assertSame(create, resolved);
        assertArrayEquals(new String[]{"Wolves"}, commands.argumentsFor("clan", args, resolved));
    }

    @Test
    @DisplayName("A sub-command attached by @SubCommand loses its name, as it always did")
    void anAnnotatedSubCommandLosesItsName() {
        final String[] args = {"legacy", "a", "b"};

        assertArrayEquals(new String[]{"a", "b"},
                commands.argumentsFor("clan", args, commands.getCommand("clan", args).orElseThrow()));
    }

    @Test
    @DisplayName("Reached through an alias, a sub-command still loses only its own name")
    void throughAnAlias() {
        final String[] args = {"create", "Wolves"};

        assertArrayEquals(new String[]{"Wolves"},
                commands.argumentsFor("c", args, commands.getCommand("c", args).orElseThrow()));
    }

    @Test
    @DisplayName("The command itself keeps every argument")
    void theCommandItselfKeepsItsArguments() {
        final String[] args = {"Wolves"};

        assertArrayEquals(args, commands.argumentsFor("clan", args, commands.getCommand("clan", args).orElseThrow()));
    }

    private static class Named extends Command {

        private final String name;

        Named(String name) {
            this.name = name;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getDescription() {
            return name;
        }

        @Override
        public void execute(Player player, Client client, String... args) {
        }
    }

    @SubCommand(Named.class)
    private static final class Annotated extends Named {

        Annotated() {
            super("legacy");
        }
    }

}
