package me.mykindos.betterpvp.champions.settings;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.properties.ChampionsPropertyListener;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Champions player properties and settings.
 */
public final class SettingsFeature extends BaseFeature {

    @Inject
    SettingsFeature(ChampionsPropertyListener championsPropertyListener,
            ChampionsSettingsListener championsSettingsListener) {
        listen(championsPropertyListener, championsSettingsListener);
    }

}
