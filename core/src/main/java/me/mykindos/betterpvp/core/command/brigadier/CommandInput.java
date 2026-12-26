package me.mykindos.betterpvp.core.command.brigadier;

import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.CommandSender;

/**
 * What a command was run with: its sender and its typed arguments.
 */
public class CommandInput {

    private final CommandContext<CommandSourceStack> context;

    public CommandInput(CommandContext<CommandSourceStack> context) {
        this.context = context;
    }

    /**
     * @throws IllegalArgumentException if the form that was run doesn't have this argument
     */
    @SuppressWarnings("unchecked")
    public <T> T get(CommandArgument<T> argument) {
        // Safe because CommandForms only accepts one CommandArgument per name, and that one's type parsed the value
        return (T) context.getArgument(argument.getName(), Object.class);
    }

    public CommandSender sender() {
        return context.getSource().getSender();
    }

    public CommandContext<CommandSourceStack> context() {
        return context;
    }
}
