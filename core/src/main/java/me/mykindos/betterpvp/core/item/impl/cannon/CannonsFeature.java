package me.mykindos.betterpvp.core.item.impl.cannon;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.impl.cannon.listener.CannonListener;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The cannon item and what happens to a cannon once it is placed: aiming, loading, firing and breaking. Built only
 * where ModelEngine, which draws the cannons, is installed.
 */
@PluginAdapter("ModelEngine")
public final class CannonsFeature implements Feature {

    private final CannonItem cannon;
    private final List<Listener> listeners;

    @Inject
    CannonsFeature(CannonItem cannon, CannonListener listener) {
        this.cannon = cannon;
        this.listeners = List.of(listener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    /** The cannon's placing cooldown comes from its item settings. */
    @Override
    public Collection<Reloadable> reloadables() {
        return List.of(cannon);
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().items(cannon).build();
    }
}
