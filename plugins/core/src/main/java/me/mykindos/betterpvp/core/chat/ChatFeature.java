package me.mykindos.betterpvp.core.chat;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.chat.commands.ChannelCommand;
import me.mykindos.betterpvp.core.chat.commands.SilenceChatCommand;
import me.mykindos.betterpvp.core.chat.filter.ChatFilterListener;
import me.mykindos.betterpvp.core.chat.filter.commands.ChatFilterCommand;
import me.mykindos.betterpvp.core.chat.filter.commands.ShadowFilterCommand;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Chat across the network: sending and filtering messages, staff chat, silencing chat, and the filter commands.
 */
public final class ChatFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;

    @Inject
    ChatFeature(ChatListener chatListener,
            AdminChatListener adminChatListener,
            ChatFilterListener chatFilterListener,
            SilenceChatCommand silenceChatCommand,
            ChannelCommand channelCommand,
            ChatFilterCommand chatFilterCommand,
            ShadowFilterCommand shadowFilterCommand) {
        this.listeners = List.of(chatListener, adminChatListener, chatFilterListener, silenceChatCommand);
        this.commands = List.of(silenceChatCommand, channelCommand, chatFilterCommand, shadowFilterCommand);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }
}
