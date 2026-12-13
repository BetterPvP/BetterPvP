package me.mykindos.betterpvp.core.chat;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.chat.commands.ChannelCommand;
import me.mykindos.betterpvp.core.chat.commands.SilenceChatCommand;
import me.mykindos.betterpvp.core.chat.filter.ChatFilterListener;
import me.mykindos.betterpvp.core.chat.filter.commands.ChatFilterCommand;
import me.mykindos.betterpvp.core.chat.filter.commands.ShadowFilterCommand;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Chat across the network: sending and filtering messages, staff chat, silencing chat, and the filter commands.
 */
public final class ChatFeature extends BaseFeature {

    @Inject
    ChatFeature(ChatListener chatListener,
            AdminChatListener adminChatListener,
            ChatFilterListener chatFilterListener,
            SilenceChatCommand silenceChatCommand,
            ChannelCommand channelCommand,
            ChatFilterCommand chatFilterCommand,
            ShadowFilterCommand shadowFilterCommand) {
        listen(chatListener, adminChatListener, chatFilterListener, silenceChatCommand);
        command(silenceChatCommand, channelCommand, chatFilterCommand, shadowFilterCommand);
    }
}
