package me.mykindos.betterpvp.core.quest;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.quest.command.QuestCommand;
import me.mykindos.betterpvp.core.quest.conversation.ConversationListener;
import me.mykindos.betterpvp.core.quest.conversation.ConversationRegistry;
import me.mykindos.betterpvp.core.quest.npc.QuestGiverListener;

/**
 * Quests and conversations: progress, quest givers, the tracker on the HUD, /quest, and loading both from the
 * published content.
 */
public final class QuestsFeature extends BaseFeature {

    @Inject
    QuestsFeature(QuestRegistry questRegistry, ConversationRegistry conversationRegistry, QuestListener questListener,
                  QuestTrackerHud trackerHud, QuestGiverListener giverListener,
                  ConversationListener conversationListener, QuestCommand command) {
        listen(questListener, trackerHud, giverListener, conversationListener);
        command(command);
        reload(questRegistry, conversationRegistry);
    }
}
