package me.mykindos.betterpvp.core.command.brigadier;

import com.mojang.brigadier.builder.ArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;

/**
 * One word or value of a command form, in the order a player types them.
 */
public sealed interface CommandPart permits CommandArgument, CommandLiteral {

    String getName();

    /**
     * How the usage shows this part.
     */
    String usage();

    boolean canUse(CommandSourceStack source);

    ArgumentBuilder<CommandSourceStack, ?> node();
}
