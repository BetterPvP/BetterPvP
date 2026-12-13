package me.mykindos.betterpvp.core.command.listener;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Runs typed player and console commands through core's command tree, and trims the command list each player is sent
 * to the commands they may use.
 */
public final class CommandDispatchFeature extends BaseFeature {

    @Inject
    CommandDispatchFeature(CommandListener commandListener) {
        listen(commandListener);
    }
}
