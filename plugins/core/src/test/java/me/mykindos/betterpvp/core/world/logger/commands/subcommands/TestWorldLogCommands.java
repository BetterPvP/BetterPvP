package me.mykindos.betterpvp.core.world.logger.commands.subcommands;

import me.mykindos.betterpvp.core.world.logger.WorldLogHandler;

/**
 * World logger commands for tests outside this package, whose injected constructors are package-private.
 */
public final class TestWorldLogCommands {

    private TestWorldLogCommands() {
    }

    public static PageSubCommand page(WorldLogHandler handler) {
        return new PageSubCommand(handler);
    }
}
