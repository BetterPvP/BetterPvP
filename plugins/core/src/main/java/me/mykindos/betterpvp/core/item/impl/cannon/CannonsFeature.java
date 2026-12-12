package me.mykindos.betterpvp.core.item.impl.cannon;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.item.impl.cannon.listener.CannonListener;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonFactory;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonService;

/**
 * The cannon item and what happens to a cannon once it is placed: aiming, loading, firing and breaking. Built only
 * where ModelEngine, which draws the cannons, is installed.
 */
@PluginAdapter("ModelEngine")
public final class CannonsFeature extends BaseFeature {

    private final CannonFactory factory;

    @Inject
    CannonsFeature(CannonItem cannon, CannonListener listener, CannonService service, CannonFactory factory) {
        this.factory = factory;
        listen(listener);
        // The cannon's placing cooldown comes from its item settings, and placed cannons refresh from theirs.
        reload(cannon, service);
        provide().items(cannon);
    }

    @Override
    public void enable() {
        factory.start();
    }

    @Override
    public void disable() {
        factory.stop();
    }
}
