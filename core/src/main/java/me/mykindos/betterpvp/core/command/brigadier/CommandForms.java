package me.mykindos.betterpvp.core.command.brigadier;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Value;

/**
 * The forms a command can be run in, such as {@code /x} and {@code /x <player>}, and the command tree they make up.
 */
final class CommandForms {

    @Value
    private static class Form {
        List<CommandArgument<?>> arguments;
        Command<CommandSourceStack> command;
    }

    private final List<Form> forms = new ArrayList<>();
    private final Map<String, CommandArgument<?>> argumentsByName = new HashMap<>();

    /**
     * @throws IllegalArgumentException if this form already exists, or an argument shares its name with a different one.
     * Brigadier merges nodes by name, so either would silently drop one of the two.
     */
    void add(List<CommandArgument<?>> arguments, Command<CommandSourceStack> command) {
        if (hasForm(arguments)) {
            throw new IllegalArgumentException("Duplicate command form " + usage(arguments));
        }
        for (CommandArgument<?> argument : arguments) {
            final CommandArgument<?> existing = argumentsByName.putIfAbsent(argument.getName(), argument);
            if (existing != null && existing != argument) {
                throw new IllegalArgumentException("Two different arguments are named " + argument.getName());
            }
        }
        forms.add(new Form(arguments, command));
    }

    void addTo(LiteralArgumentBuilder<CommandSourceStack> root) {
        forms.forEach(form -> attach(root, form.getArguments(), form.getCommand()));
    }

    /**
     * Makes every incomplete form run {@code hint}, so leaving out an argument explains the command.
     */
    void addHintsTo(LiteralArgumentBuilder<CommandSourceStack> root, Command<CommandSourceStack> hint) {
        final Set<List<CommandArgument<?>>> incomplete = new LinkedHashSet<>();
        for (Form form : forms) {
            for (int length = 0; length < form.getArguments().size(); length++) {
                incomplete.add(form.getArguments().subList(0, length));
            }
        }
        incomplete.stream()
                .filter(arguments -> !hasForm(arguments))
                .forEach(arguments -> attach(root, arguments, hint));
    }

    /**
     * @return one line per form {@code source} can use, each starting with {@code prefix}
     */
    String usages(String prefix, CommandSourceStack source) {
        return forms.stream()
                .map(Form::getArguments)
                .filter(arguments -> arguments.stream().allMatch(argument -> argument.canUse(source)))
                .map(arguments -> prefix + usage(arguments))
                .collect(Collectors.joining("\n"));
    }

    private boolean hasForm(List<CommandArgument<?>> arguments) {
        return forms.stream().anyMatch(form -> form.getArguments().equals(arguments));
    }

    private static String usage(List<CommandArgument<?>> arguments) {
        return arguments.stream().map(argument -> " <" + argument.getName() + ">").collect(Collectors.joining());
    }

    private static void attach(LiteralArgumentBuilder<CommandSourceStack> root, List<CommandArgument<?>> arguments,
                               Command<CommandSourceStack> command) {
        if (arguments.isEmpty()) {
            root.executes(command);
            return;
        }
        ArgumentBuilder<CommandSourceStack, ?> chain = null;
        for (CommandArgument<?> argument : arguments.reversed()) {
            final RequiredArgumentBuilder<CommandSourceStack, ?> node = argument.node();
            if (chain == null) {
                node.executes(command);
            } else {
                node.then(chain);
            }
            chain = node;
        }
        // Brigadier merges this chain into the forms already on root that start with the same arguments
        root.then(chain);
    }
}
