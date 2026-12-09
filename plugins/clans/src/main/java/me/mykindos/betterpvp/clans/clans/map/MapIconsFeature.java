package me.mykindos.betterpvp.clans.clans.map;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Map icons placed from Mapper's {@code icon:} datapoints.
 */
@PluginAdapter("Mapper")
public final class MapIconsFeature extends BaseFeature {

    @Inject
    MapIconsFeature(MapperIconProvider iconProvider) {
        listen(iconProvider);
    }

}
