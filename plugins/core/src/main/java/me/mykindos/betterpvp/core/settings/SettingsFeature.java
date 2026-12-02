package me.mykindos.betterpvp.core.settings;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.settings.commands.SettingsCommand;
import me.mykindos.betterpvp.core.settings.listeners.SettingsListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The settings menu and core's own page of general settings.
 */
public final class SettingsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;

    @Inject
    SettingsFeature(SettingsListener settingsListener, SettingsCommand settingsCommand) {
        this.listeners = List.of(settingsListener);
        this.commands = List.of(settingsCommand);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }
}
