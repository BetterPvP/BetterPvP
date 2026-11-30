package me.mykindos.betterpvp.clans.clans.writer;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/** Has the change feed look for clan changes it missed every few seconds. */
@BPvPListener
@Singleton
public class ClanChangeWatch implements Listener {

    private final ClanChangeFeed feed;

    @Inject
    ClanChangeWatch(@NotNull ClanChangeFeed feed) {
        this.feed = feed;
    }

    @UpdateEvent(delay = 15_000, isAsync = true)
    public void checkForMissedChanges() {
        feed.checkForMissedChanges();
    }
}
