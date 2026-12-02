package me.mykindos.betterpvp.clans.world.camp;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * What stands in a camp, placed from Mapper markers.
 */
@PluginAdapter("Mapper")
public final class CampContentFeature implements Feature {

    private final CampContent content;

    @Inject
    CampContentFeature(CampContent content) {
        this.content = content;
    }

    @Override
    public void enable() {
        content.register();
    }

}
