package me.mykindos.betterpvp.core.quest.npc;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * Spawns the quest NPCs at the points Mapper marks in each world. Built only where Mapper is installed.
 */
@PluginAdapter("Mapper")
public final class QuestNpcsFeature implements Feature {

    private final QuestNpcContent content;

    @Inject
    QuestNpcsFeature(QuestNpcContent content) {
        this.content = content;
    }

    @Override
    public void enable() {
        content.register();
    }
}
