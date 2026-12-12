package me.mykindos.betterpvp.core.repair;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The salvage station item, and salvaging held gear at a placed one.
 */
public final class SalvageFeature extends BaseFeature {

    @Inject
    SalvageFeature(SalvageStation station, SalvageStationListener listener) {
        listen(listener);
        provide().items(station);
    }
}
