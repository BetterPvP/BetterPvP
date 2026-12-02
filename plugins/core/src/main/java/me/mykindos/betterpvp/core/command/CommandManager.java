package me.mykindos.betterpvp.core.command;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.manager.Manager;

import java.util.List;
import java.util.Arrays;
import java.util.Optional;

@Singleton
public class CommandManager extends Manager<String, ICommand> {

    @Inject
    CommandManager() {
    }

    public Optional<ICommand> getCommand(String name) {
        return objects.values().stream()
                .filter(command -> command.getName().equalsIgnoreCase(name) || command.getAliases().contains(name))
                .findFirst();
    }

    public Optional<ICommand> getCommand(String name, String[] args) {
        Optional<ICommand> baseCommand = getCommand(name);
        if (baseCommand.isPresent()) {
            ICommand command = baseCommand.get();
            for (String arg : args) {
                Optional<ICommand> subCommand = command.getSubCommand(arg);
                if (subCommand.isPresent()) {
                    command = subCommand.get();
                } else {
                    break;
                }
            }

            return Optional.of(command);

        }

        return Optional.empty();
    }

    /**
     * The arguments a resolved command receives. A sub-command doesn't get the token that named it, so
     * {@code /clan create Wolves} hands the create sub-command just {@code Wolves}. Any command found below the named
     * one counts, whether it was attached by {@code @SubCommand} or passed to its parent's constructor.
     */
    public String[] argumentsFor(String name, String[] args, ICommand resolved) {
        final boolean subCommand = getCommand(name).map(base -> base != resolved).orElse(false);
        if (!subCommand) {
            return args;
        }
        final int subCommandIndex = getSubCommandIndex(name, args);
        return args.length > 1 ? Arrays.copyOfRange(args, subCommandIndex + 1, args.length) : new String[]{};
    }

    public int getSubCommandIndex(String command, String[] args) {
        for (int i = 0; i < args.length; i++) {
            if (args[i].equalsIgnoreCase(command)) {
                return i;
            }
        }
        return 0;
    }


    public Optional<ICommand> getCommandByAlias(String search) {
        return objects.values().stream().filter(command -> command.getAliases().contains(search)).findFirst();
    }


    public void loadFromList(List<ICommand> objects) {
        objects.forEach(command -> addObject(command.getName(), command));
    }
}
