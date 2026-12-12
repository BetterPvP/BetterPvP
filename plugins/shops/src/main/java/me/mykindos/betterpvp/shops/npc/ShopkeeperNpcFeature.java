package me.mykindos.betterpvp.shops.npc;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Shopkeeper NPCs spawned at the main world's {@code shops:<type>} data points.
 */
@PluginAdapter("Mapper")
@PluginAdapter("ModelEngine")
public final class ShopkeeperNpcFeature extends BaseFeature {

    private final ShopsSceneContent sceneContent;

    @Inject
    ShopkeeperNpcFeature(ShopsNPCListener npcListener, ShopsSceneContent sceneContent) {
        listen(npcListener);
        this.sceneContent = sceneContent;
    }

    @Override
    public void enable() {
        sceneContent.register();
    }

}
