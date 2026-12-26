package me.mykindos.betterpvp.core.quest.npc;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Spawns the quest NPCs at the datapoints in each world.
 */
public final class QuestNpcsFeature extends BaseFeature {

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
