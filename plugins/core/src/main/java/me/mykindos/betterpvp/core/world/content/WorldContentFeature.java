package me.mykindos.betterpvp.core.world.content;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Loads each world's content from its Mapper data as the world loads. Built only where Mapper is installed.
 */
@PluginAdapter("Mapper")
public final class WorldContentFeature extends BaseFeature {

    @Inject
    WorldContentFeature(WorldContentListener listener) {
        listen(listener);
    }
}
