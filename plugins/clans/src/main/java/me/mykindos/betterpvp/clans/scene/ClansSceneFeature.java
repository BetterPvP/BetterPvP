package me.mykindos.betterpvp.clans.scene;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The Clans NPCs, such as the travel hub NPC, placed from Mapper markers in the main world. Built only where Mapper and ModelEngine are installed.
 */
@PluginAdapter("Mapper")
@PluginAdapter("ModelEngine")
public final class ClansSceneFeature extends BaseFeature {

    private final ClansSceneContent content;

    @Inject
    ClansSceneFeature(ClansSceneContent content) {
        this.content = content;
    }

    @Override
    public void enable() {
        content.register();
    }

}
