package me.mykindos.betterpvp.core.models;

import dev.brauw.golem.api.Forma;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.placedmodel.ModelDrawer;

/** Shows the models that builders placed in worlds and structures. */
@PluginAdapter("Golem")
public final class PlacedModelsFeature extends BaseFeature {

    @Inject
    PlacedModelsFeature(Core core, Provider<Forma> forma) {
        listen(new ModelDrawer(forma::get, core.getSLF4JLogger()));
    }
}
