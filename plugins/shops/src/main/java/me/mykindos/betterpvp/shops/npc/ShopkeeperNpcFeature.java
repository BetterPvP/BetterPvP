package me.mykindos.betterpvp.shops.npc;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Shopkeeper NPCs spawned at the main world's {@code shops:<type>} data points.
 */
@PluginAdapter("Mapper")
@PluginAdapter("ModelEngine")
public final class ShopkeeperNpcFeature implements Feature {

    private final List<Listener> listeners;
    private final ShopsSceneContent sceneContent;

    @Inject
    ShopkeeperNpcFeature(ShopsNPCListener npcListener, ShopsSceneContent sceneContent) {
        this.listeners = List.of(npcListener);
        this.sceneContent = sceneContent;
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public void enable() {
        sceneContent.register();
    }

}
