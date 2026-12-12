package me.mykindos.betterpvp.clans.settings;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The Clans page of the player settings menu.
 */
public final class ClansSettingsFeature extends BaseFeature {

    @Inject
    ClansSettingsFeature(ClansSettingsListener clansSettingsListener) {
        listen(clansSettingsListener);
    }

}
