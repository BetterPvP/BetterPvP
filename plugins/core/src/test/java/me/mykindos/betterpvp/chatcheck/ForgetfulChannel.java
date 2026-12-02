package me.mykindos.betterpvp.chatcheck;

import me.mykindos.betterpvp.core.chat.channels.ChatChannel;
import me.mykindos.betterpvp.core.chat.channels.IChatChannel;

/**
 * A channel that never says who hears it, kept apart from core's packages so only the check that looks for it finds it.
 */
public class ForgetfulChannel implements IChatChannel {

    @Override
    public ChatChannel getChannel() {
        return ChatChannel.SERVER;
    }
}
