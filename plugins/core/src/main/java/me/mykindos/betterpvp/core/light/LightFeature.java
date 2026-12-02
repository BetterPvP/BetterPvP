package me.mykindos.betterpvp.core.light;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.light.listener.LightListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Light sources carried by players and items.
 */
public final class LightFeature implements Feature {

    private final LightListener lightListener;

    @Inject
    LightFeature(LightListener lightListener) {
        this.lightListener = lightListener;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(lightListener);
    }
}
