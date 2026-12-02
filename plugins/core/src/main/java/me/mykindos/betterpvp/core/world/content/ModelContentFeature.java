package me.mykindos.betterpvp.core.world.content;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Puts each world's ModelEngine models back as the world loads. Built only where Mapper and ModelEngine are installed.
 */
@PluginAdapter("Mapper")
@PluginAdapter("ModelEngine")
public final class ModelContentFeature implements Feature {

    private final ModelContentListener listener;

    @Inject
    ModelContentFeature(ModelContentListener listener) {
        this.listener = listener;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(listener);
    }
}
