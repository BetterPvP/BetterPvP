package me.mykindos.betterpvp.core.framework.statusbar;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The status bar a player sees above the hotbar.
 */
public final class StatusBarFeature extends BaseFeature {

    @Inject
    StatusBarFeature(StatusBarListener statusBarListener) {
        listen(statusBarListener);
    }
}
