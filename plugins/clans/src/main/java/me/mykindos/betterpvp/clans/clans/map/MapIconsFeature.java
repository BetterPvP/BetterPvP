package me.mykindos.betterpvp.clans.clans.map;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Map icons placed from {@code icon:} datapoints.
 */
public final class MapIconsFeature extends BaseFeature {

    @Inject
    MapIconsFeature(MapIconProvider iconProvider) {
        listen(iconProvider);
        reload(iconProvider);
    }

}
