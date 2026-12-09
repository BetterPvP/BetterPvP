package me.mykindos.betterpvp.core.framework.inviting;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Clearing invites once they expire.
 */
public final class InvitesFeature extends BaseFeature {

    @Inject
    InvitesFeature(InviteListener inviteListener) {
        tick(inviteListener);
    }
}
