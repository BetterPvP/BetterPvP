package me.mykindos.betterpvp.core.playerstate.session;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Each player's lease and saved state across servers: claimed as they log in, saved and released when they quit or the
 * server drains, kept alive by a heartbeat, and saved every minute while they play.
 */
public final class PlayerHandoffFeature extends BaseFeature {

    @Inject
    PlayerHandoffFeature(PlayerHandoffListener playerHandoffListener) {
        listen(playerHandoffListener);
    }
}
