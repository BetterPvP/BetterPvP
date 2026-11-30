package me.mykindos.betterpvp.clans.scene;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * Text displays placed from Mapper markers in the main world. Built only where Mapper is installed.
 */
@PluginAdapter("Mapper")
public final class ClansTextDisplayFeature implements Feature {

    private final ClansTextDisplayContent content;

    @Inject
    ClansTextDisplayFeature(ClansTextDisplayContent content) {
        this.content = content;
    }

    @Override
    public void enable() {
        content.register();
    }

}
