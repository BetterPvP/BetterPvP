package me.mykindos.betterpvp.clans.clans.core.mailbox;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The clan mailbox, where items sent to a clan wait to be collected.
 */
public final class ClanMailboxFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClanMailboxFeature(ClanMailboxListener clanMailboxListener) {
        this.listeners = List.of(clanMailboxListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
