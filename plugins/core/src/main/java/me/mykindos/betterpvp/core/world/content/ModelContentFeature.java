package me.mykindos.betterpvp.core.world.content;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Puts each world's ModelEngine models back as the world loads. Built only where Mapper and ModelEngine are installed.
 */
@PluginAdapter("Mapper")
@PluginAdapter("ModelEngine")
public final class ModelContentFeature extends BaseFeature {

    @Inject
    ModelContentFeature(ModelContentListener listener) {
        listen(listener);
    }
}
