package me.mykindos.betterpvp.core.world.logger;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.world.logger.commands.WorldLoggerCommand;

/**
 * Logs block and item changes in the world, and /worldlogger to inspect, page through and roll them back.
 */
public final class WorldLoggerFeature extends BaseFeature {

    @Inject
    WorldLoggerFeature(WorldLogListener listener, WorldLoggerCommand command) {
        listen(listener);
        command(command);
    }
}
