package me.mykindos.betterpvp.clans.world.ship;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * The helm on each moored ship, which opens the voyage menu.
 */
@PluginAdapter("Mapper")
public final class ShipHelmsFeature implements Feature {

    private final ShipHelms helms;

    @Inject
    ShipHelmsFeature(ShipHelms helms) {
        this.helms = helms;
    }

    @Override
    public void enable() {
        helms.register();
    }

}
