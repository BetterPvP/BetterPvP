package me.mykindos.betterpvp.core.world.logger.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;

/**
 * Block change logging tools: {@code inspect}, {@code page}, {@code rollback}, {@code restore} and
 * {@code restorechunk}.
 */
@Singleton
public class WorldLoggerCommand extends BrigadierCommand {

    /**
     * The {@code radius:<n> time:<t> [player:<name>]} filters rollback and restore take, suggesting each filter not
     * typed yet.
     */
    public static final CommandArgument<String> FILTERS = CommandArgument.of("filters", StringArgumentType::greedyString)
            .suggestsWith((context, builder) -> {
                final String typed = builder.getRemaining();
                final int lastSpace = typed.lastIndexOf(' ');
                final String current = typed.substring(lastSpace + 1).toLowerCase();
                final SuggestionsBuilder next = builder.createOffset(builder.getStart() + lastSpace + 1);
                suggestFilter(next, typed, current, "radius:");
                suggestFilter(next, typed, current, "time:");
                suggestFilter(next, typed, current, "player:");
                return next.buildFuture();
            });

    @Inject
    public WorldLoggerCommand(ClientManager clientManager) {
        super(clientManager, "worldlogger", "core.command.world-logger.description");
        getAliases().add("wl");
        getAliases().add("co");
    }

    private static void suggestFilter(SuggestionsBuilder builder, String typed, String current, String filter) {
        if (filter.startsWith(current) && !typed.contains(filter)) {
            builder.suggest(filter);
        }
    }
}
