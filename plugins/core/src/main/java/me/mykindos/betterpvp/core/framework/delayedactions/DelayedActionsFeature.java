package me.mykindos.betterpvp.core.framework.delayedactions;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Actions that take a moment to finish, cancelled when the player moves, teleports or is hit.
 */
public final class DelayedActionsFeature extends BaseFeature {

    @Inject
    DelayedActionsFeature(DelayedActionListener delayedActionListener) {
        listen(delayedActionListener);
    }
}
