package me.mykindos.betterpvp.core.command.brigadier;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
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
public final class CommandArgument<T> {

    private final String name;
    private final Supplier<? extends ArgumentType<T>> type;
    private final Predicate<CommandSourceStack> requirement;
    @Nullable
    private final Function<CommandSourceStack, Stream<String>> suggestions;

    private CommandArgument(String name, Supplier<? extends ArgumentType<T>> type, Predicate<CommandSourceStack> requirement,
                            @Nullable Function<CommandSourceStack, Stream<String>> suggestions) {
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
        return new CommandArgument<>(name, type, requirement, suggestions);
    }

    public String getName() {
        return name;
    }

    boolean canUse(CommandSourceStack source) {
        return requirement.test(source);
    }

    RequiredArgumentBuilder<CommandSourceStack, T> node() {
        if (suggestions == null) {
            return BrigadierNodes.argument(name, type.get(), requirement);
        }
        return BrigadierNodes.argument(name, type.get())
                .requires(requirement)
                .suggests((context, builder) -> {
                    if (requirement.test(context.getSource())) {
                        suggestions.apply(context.getSource())
                                .filter(value -> value.toLowerCase().startsWith(builder.getRemainingLowerCase()))
                                .forEach(builder::suggest);
                    }
                    return builder.buildFuture();
                });
    }
}
