package me.mykindos.betterpvp.clans.clans.listeners;

import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import org.jetbrains.annotations.NotNull;

/**
 * Builds this package's injected classes for tests in other packages, so their constructors stay
 * package-private.
 */
public final class ListenerFixtures {

    private ListenerFixtures() {
    }

    public static @NotNull ClanPropertyListener clanPropertyListener(@NotNull ClanManager clanManager,
                                                                     @NotNull ClientManager clientManager,
                                                                     @NotNull ClanWriter writer) {
        return new ClanPropertyListener(clanManager, clientManager, writer);
    }

}
