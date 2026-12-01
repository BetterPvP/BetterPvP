package me.mykindos.betterpvp.core.chat.channels;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.world.site.Presence;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/**
 * Who hears the server channel: whoever is present with the sender. {@link ServerChatChannel} is the channel a
 * player holds, and it carries no services, so the chat listener asks this instead.
 */
@Singleton
public class ServerChannelAudience {

    private final Presence presence;

    @Inject
    ServerChannelAudience(Presence presence) {
        this.presence = presence;
    }

    public @NotNull Collection<? extends Player> around(@NotNull Player sender) {
        return presence.around(sender);
    }
}
