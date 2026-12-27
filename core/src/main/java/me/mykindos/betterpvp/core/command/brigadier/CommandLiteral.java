package me.mykindos.betterpvp.core.command.brigadier;

import com.mojang.brigadier.builder.ArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.function.Predicate;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;

/**
 * A fixed word in a command form, such as {@code reload} in {@code /core reload}. Two literals with the same word are
 * equal, so forms that start with it share its branch.
 */
@Value
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public final class CommandLiteral implements CommandPart {

    private static final Predicate<CommandSourceStack> ANYONE = source -> true;

    String name;
    Predicate<CommandSourceStack> requirement;

    public static CommandLiteral of(String name) {
        return new CommandLiteral(name, ANYONE);
    }

    /**
     * @return a copy that only senders passing {@code requirement} can see and use. Forms that share it need the same instance.
     */
    public CommandLiteral requires(Predicate<CommandSourceStack> requirement) {
        return new CommandLiteral(name, requirement);
    }

    @Override
    public String usage() {
        return name;
    }

    @Override
    public boolean canUse(CommandSourceStack source) {
        return requirement.test(source);
    }

    @Override
    public ArgumentBuilder<CommandSourceStack, ?> node() {
        return BrigadierNodes.literal(name).requires(requirement);
    }
}
