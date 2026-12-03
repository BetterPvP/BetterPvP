package me.mykindos.betterpvp.clans.world.residents;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * Residents placed from Mapper markers in every world.
 */
@PluginAdapter("Mapper")
public final class ResidentsFeature implements Feature {

    private final Residents residents;

    @Inject
    ResidentsFeature(Residents residents) {
        this.residents = residents;
    }

    @Override
    public void enable() {
        residents.register();
    }

}
