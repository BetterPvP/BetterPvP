package me.mykindos.betterpvp.core.framework.inviting;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Clearing invites once they expire.
 */
public final class InvitesFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    InvitesFeature(InviteListener inviteListener) {
        this.listeners = List.of(inviteListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
