package me.mykindos.betterpvp.core.command.brigadier;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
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
        List<CommandPart> parts;
        Command<CommandSourceStack> command;
    }

    private final List<Form> forms = new ArrayList<>();
    private final Map<List<CommandPart>, Map<String, CommandPart>> partsByPlace = new HashMap<>();

    /**
     * @throws IllegalArgumentException if this form already exists, names two arguments the same, or has a part that
     * shares its place and name with a different one. Brigadier merges nodes by name, so each would silently drop one.
     */
    void add(List<CommandPart> parts, Command<CommandSourceStack> command) {
        if (hasForm(parts)) {
            throw new IllegalArgumentException("Duplicate command form" + usage(parts));
        }
        final Set<String> argumentNames = new HashSet<>();
        for (int place = 0; place < parts.size(); place++) {
            final CommandPart part = parts.get(place);
            if (part instanceof CommandArgument<?> && !argumentNames.add(part.getName())) {
                throw new IllegalArgumentException("Two arguments of one form are named " + part.getName());
            }
            final CommandPart existing = partsByPlace.computeIfAbsent(parts.subList(0, place), before -> new HashMap<>())
                    .putIfAbsent(part.getName(), part);
            if (existing != null && !existing.equals(part)) {
                throw new IllegalArgumentException("Two different parts are named " + part.getName());
            }
        }
        forms.add(new Form(parts, command));
    }

    void addTo(LiteralArgumentBuilder<CommandSourceStack> root) {
        forms.forEach(form -> attach(root, form.getParts(), form.getCommand()));
    }

    /**
     * Makes every incomplete form run {@code hint}, so leaving out an argument explains the command.
     */
    void addHintsTo(LiteralArgumentBuilder<CommandSourceStack> root, Command<CommandSourceStack> hint) {
        final Set<List<CommandPart>> incomplete = new LinkedHashSet<>();
        for (Form form : forms) {
            for (int length = 0; length < form.getParts().size(); length++) {
                incomplete.add(form.getParts().subList(0, length));
            }
        }
        incomplete.stream()
                .filter(parts -> !hasForm(parts))
                .forEach(parts -> attach(root, parts, hint));
    }

    /**
     * @return one line per form {@code source} can use, each starting with {@code prefix}
     */
    String usages(String prefix, CommandSourceStack source) {
        return forms.stream()
                .map(Form::getParts)
                .filter(parts -> parts.stream().allMatch(part -> part.canUse(source)))
                .map(parts -> prefix + usage(parts))
                .collect(Collectors.joining("\n"));
    }

    private boolean hasForm(List<CommandPart> parts) {
        return forms.stream().anyMatch(form -> form.getParts().equals(parts));
    }

    private static String usage(List<CommandPart> parts) {
        return parts.stream().map(part -> " " + part.usage()).collect(Collectors.joining());
    }

    private static void attach(LiteralArgumentBuilder<CommandSourceStack> root, List<CommandPart> parts,
                               Command<CommandSourceStack> command) {
        if (parts.isEmpty()) {
            root.executes(command);
            return;
        }
        ArgumentBuilder<CommandSourceStack, ?> chain = null;
        for (CommandPart part : parts.reversed()) {
            final ArgumentBuilder<CommandSourceStack, ?> node = part.node();
            if (chain == null) {
                node.executes(command);
            } else {
                node.then(chain);
            }
            chain = node;
        }
        // Brigadier merges this chain into the forms already on root that start with the same parts
        root.then(chain);
    }
}
