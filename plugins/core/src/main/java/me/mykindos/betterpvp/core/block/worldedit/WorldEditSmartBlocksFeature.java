package me.mykindos.betterpvp.core.block.worldedit;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Hooks smart blocks into WorldEdit's edit sessions. The hook doesn't change any edit yet.
 */
@PluginAdapter("WorldEdit")
public final class WorldEditSmartBlocksFeature extends BaseFeature {

    private final WorldEditSmartBlockAdapter adapter;

    @Inject
    WorldEditSmartBlocksFeature(WorldEditSmartBlockAdapter adapter) {
        this.adapter = adapter;
    }

    @Override
    public void enable() {
        adapter.register();
    }

    @Override
    public void disable() {
        adapter.unregister();
    }
}
