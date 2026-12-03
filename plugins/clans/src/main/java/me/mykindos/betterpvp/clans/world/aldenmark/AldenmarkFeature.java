package me.mykindos.betterpvp.clans.world.aldenmark;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * What stands on Aldenmark.
 */
@PluginAdapter("Mapper")
public final class AldenmarkFeature implements Feature {

    private final Aldenmark aldenmark;

    @Inject
    AldenmarkFeature(Aldenmark aldenmark) {
        this.aldenmark = aldenmark;
    }

    @Override
    public void enable() {
        aldenmark.register();
    }

}
