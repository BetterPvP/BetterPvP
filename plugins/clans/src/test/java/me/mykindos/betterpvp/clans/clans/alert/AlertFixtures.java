package me.mykindos.betterpvp.clans.clans.alert;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import org.jetbrains.annotations.NotNull;

/**
 * Builds this package's injected classes for tests in other packages, so their constructors stay
 * package-private.
 */
public final class AlertFixtures {

    private AlertFixtures() {
    }

    public static @NotNull ClanAlerts clanAlerts(@NotNull Clans clans, @NotNull ClanManager clanManager,
                                                 @NotNull MessageBus bus) {
        return new ClanAlerts(clans, clanManager, bus);
    }

}
