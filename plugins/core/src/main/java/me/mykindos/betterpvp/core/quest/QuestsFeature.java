package me.mykindos.betterpvp.core.quest;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.quest.command.QuestCommand;
import me.mykindos.betterpvp.core.quest.conversation.ConversationListener;
import me.mykindos.betterpvp.core.quest.conversation.ConversationRegistry;
import me.mykindos.betterpvp.core.quest.npc.QuestGiverListener;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Quests and conversations: progress, quest givers, the tracker on the HUD, /quest, and loading both from the
 * published content.
 */
public final class QuestsFeature implements Feature {

    private final QuestRegistry questRegistry;
    private final ConversationRegistry conversationRegistry;
    private final QuestListener questListener;
    private final QuestTrackerHud trackerHud;
    private final QuestGiverListener giverListener;
    private final ConversationListener conversationListener;
    private final QuestCommand command;

    @Inject
    QuestsFeature(QuestRegistry questRegistry, ConversationRegistry conversationRegistry, QuestListener questListener,
                  QuestTrackerHud trackerHud, QuestGiverListener giverListener,
                  ConversationListener conversationListener, QuestCommand command) {
        this.questRegistry = questRegistry;
        this.conversationRegistry = conversationRegistry;
        this.questListener = questListener;
        this.trackerHud = trackerHud;
        this.giverListener = giverListener;
        this.conversationListener = conversationListener;
        this.command = command;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(questListener, trackerHud, giverListener, conversationListener);
    }

    @Override
    public Collection<Command> commands() {
        return List.of(command);
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return List.of(questRegistry, conversationRegistry);
    }
}
