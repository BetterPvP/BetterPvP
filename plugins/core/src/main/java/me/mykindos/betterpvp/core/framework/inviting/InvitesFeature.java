package me.mykindos.betterpvp.core.framework.inviting;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * Clearing invites once they expire.
 */
public final class InvitesFeature implements Feature {

    private final InviteListener inviteListener;

    @Inject
    InvitesFeature(InviteListener inviteListener) {
        this.inviteListener = inviteListener;
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(inviteListener);
    }
}
