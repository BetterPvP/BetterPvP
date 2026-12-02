package me.mykindos.betterpvp.proxy.network;

import me.mykindos.betterpvp.network.protocol.ServerKicks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;

import java.util.Optional;

/** Tells a kick made because a server is going away from one a server made on purpose. */
final class KickReasons {

    private KickReasons() {
    }

    /** No reason means the connection dropped. A reason marked {@link ServerKicks#CLOSING} means the server stopped. */
    static boolean serverIsGoingAway(Optional<Component> reason) {
        return reason.isEmpty() || reason.get() instanceof TranslatableComponent translatable
                && ServerKicks.CLOSING.equals(translatable.key());
    }
}
