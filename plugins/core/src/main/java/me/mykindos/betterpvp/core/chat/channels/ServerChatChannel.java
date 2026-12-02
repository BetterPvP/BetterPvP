package me.mykindos.betterpvp.core.chat.channels;

/**
 * The channel a player speaks on by default, heard by whoever is present with them. A player holds this channel, so
 * it carries no services, and {@link ServerChannelAudience} works out who is present.
 */
public class ServerChatChannel implements IChatChannel {

    private static ServerChatChannel instance;

    @Override
    public ChatChannel getChannel() {
        return ChatChannel.SERVER;
    }

    public static ServerChatChannel getInstance() {
        if(instance == null){
            instance = new ServerChatChannel();
        }
        return instance;
    }

}
