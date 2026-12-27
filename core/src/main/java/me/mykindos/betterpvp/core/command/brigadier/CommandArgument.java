package me.mykindos.betterpvp.core.command.brigadier;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.jetbrains.annotations.Nullable;

/**
 * One typed argument of a command. It names the argument in the command tree and reads its value back through
 * {@link CommandInput#get(CommandArgument)}, so the name and type are only written once.
 *
 * @param <T> the type of the parsed value
 */
public final class CommandArgument<T> implements CommandPart {

    private final String name;
    private final Supplier<? extends ArgumentType<T>> type;
    private final Predicate<CommandSourceStack> requirement;
    @Nullable
    private final SuggestionProvider<CommandSourceStack> suggestions;

    private CommandArgument(String name, Supplier<? extends ArgumentType<T>> type, Predicate<CommandSourceStack> requirement,
                            @Nullable SuggestionProvider<CommandSourceStack> suggestions) {
        this.name = name;
        this.type = type;
        this.requirement = requirement;
        this.suggestions = suggestions;
    }

    /**
     * @param name the name shown to the player
     * @param type supplies the argument type. Only called when the command tree is built, because looking up a custom
     *             type needs its plugin to be running.
     */
    public static <T> CommandArgument<T> of(String name, Supplier<? extends ArgumentType<T>> type) {
        return new CommandArgument<>(name, type, source -> true, null);
    }

    /**
     * @return a copy that only senders passing {@code requirement} can see and use
     */
    public CommandArgument<T> requires(Predicate<CommandSourceStack> requirement) {
        return new CommandArgument<>(name, type, requirement, suggestions);
    }

    /**
     * @return a copy that suggests these values, narrowed to the ones starting with what has been typed
     */
    public CommandArgument<T> suggests(Function<CommandSourceStack, Stream<String>> suggestions) {
        return suggestsWith((context, builder) -> {
            suggestions.apply(context.getSource())
                    .filter(value -> value.toLowerCase().startsWith(builder.getRemainingLowerCase()))
                    .forEach(builder::suggest);
            return builder.buildFuture();
        });
    }

    /**
     * @return a copy whose suggestions come straight from {@code suggestions}, for those that depend on an earlier
     * argument or match in their own way
     */
    public CommandArgument<T> suggestsWith(SuggestionProvider<CommandSourceStack> suggestions) {
        return new CommandArgument<>(name, type, requirement, suggestions);
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String usage() {
        return "<" + name + ">";
    }

    @Override
    public boolean canUse(CommandSourceStack source) {
        return requirement.test(source);
    }

    @Override
    public RequiredArgumentBuilder<CommandSourceStack, T> node() {
        if (suggestions == null) {
            return BrigadierNodes.argument(name, type.get(), requirement);
        }
        return BrigadierNodes.argument(name, type.get())
                .requires(requirement)
                .suggests((context, builder) -> requirement.test(context.getSource())
                        ? suggestions.getSuggestions(context, builder)
                        : builder.buildFuture());
    }
}
