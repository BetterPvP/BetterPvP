package me.mykindos.betterpvp.core.framework.chat;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Answering a question in chat, for menus and commands that wait for a player to type something.
 */
public final class ChatCallbacksFeature extends BaseFeature {

    @Inject
    ChatCallbacksFeature(ChatCallbackListener chatCallbackListener) {
        listen(chatCallbackListener);
    }
}
