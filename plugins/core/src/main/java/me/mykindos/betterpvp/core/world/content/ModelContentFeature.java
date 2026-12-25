package me.mykindos.betterpvp.core.world.content;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Puts what wears models into each world once Golem has read them. Built only where Mapper and Golem are installed.
 */
@PluginAdapter("Mapper")
@PluginAdapter("Golem")
public final class ModelContentFeature extends BaseFeature {

    @Inject
    ModelContentFeature(ModelContentListener listener) {
        listen(listener);
    }
}
