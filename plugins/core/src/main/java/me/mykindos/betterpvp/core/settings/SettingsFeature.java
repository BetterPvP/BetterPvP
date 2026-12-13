package me.mykindos.betterpvp.core.settings;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.settings.commands.SettingsCommand;
import me.mykindos.betterpvp.core.settings.listeners.SettingsListener;

/**
 * The settings menu and core's own page of general settings.
 */
public final class SettingsFeature extends BaseFeature {

    @Inject
    SettingsFeature(SettingsListener settingsListener, SettingsCommand settingsCommand) {
        listen(settingsListener);
        command(settingsCommand);
    }
}
