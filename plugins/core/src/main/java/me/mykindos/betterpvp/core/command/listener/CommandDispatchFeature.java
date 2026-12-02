package me.mykindos.betterpvp.core.command.listener;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Runs typed player and console commands through core's command tree, and trims the command list each player is sent
 * to the commands they may use.
 */
public final class CommandDispatchFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    CommandDispatchFeature(CommandListener commandListener) {
        this.listeners = List.of(commandListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
