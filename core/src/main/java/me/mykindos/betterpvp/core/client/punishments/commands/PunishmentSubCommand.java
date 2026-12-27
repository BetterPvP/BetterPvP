package me.mykindos.betterpvp.core.client.punishments.commands;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.List;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * A {@code /legacypunish} subcommand. Its arguments are positional words, rules, types and times mixed with a free
 * reason, so the rest of the line is handed over as words, the way the console path also reads them.
 */
public abstract class PunishmentSubCommand extends BrigadierCommand {

    private final CommandArgument<String> arguments = CommandArgument.of("arguments", StringArgumentType::greedyString)
            .suggestsWith((context, builder) -> {
                final String typed = builder.getRemaining();
                final SuggestionsBuilder next = builder.createOffset(builder.getStart() + typed.lastIndexOf(' ') + 1);
                suggestions(context.getSource().getSender(), typed.split(" ", -1)).forEach(next::suggest);
                return next.buildFuture();
            });

    protected PunishmentSubCommand(ClientManager clientManager, String name, String descriptionKey) {
        super(clientManager, name, descriptionKey);
        anySender(input -> run(input));
        anySender(input -> run(input, input.get(arguments).trim().split("\\s+")), arguments);
    }

    /**
     * Runs for a player executor.
     */
    protected abstract void execute(Player player, Client client, String... args);

    /**
     * Runs for any other sender, such as the console.
     */
    protected abstract void execute(CommandSender sender, String[] args);

    /**
     * Completions for the word being typed, given every word so far.
     */
    protected abstract List<String> suggestions(CommandSender sender, String[] args);

    private void run(CommandInput input, String... args) throws CommandSyntaxException {
        if (input.context().getSource().getExecutor() instanceof Player player) {
            execute(player, getClientFromExecutor(input.context()), args);
        } else {
            execute(input.sender(), args);
        }
    }
}
