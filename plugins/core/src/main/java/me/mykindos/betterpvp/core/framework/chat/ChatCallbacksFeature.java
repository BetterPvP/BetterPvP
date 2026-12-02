package me.mykindos.betterpvp.core.framework.chat;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Answering a question in chat, for menus and commands that wait for a player to type something.
 */
public final class ChatCallbacksFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ChatCallbacksFeature(ChatCallbackListener chatCallbackListener) {
        this.listeners = List.of(chatCallbackListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
