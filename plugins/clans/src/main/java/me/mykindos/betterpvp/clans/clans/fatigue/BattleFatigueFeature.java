package me.mykindos.betterpvp.clans.clans.fatigue;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Battle fatigue: dying again and again in a fight builds fatigue, which holds the player in the void world before
 * they respawn and slows their trip home.
 */
public final class BattleFatigueFeature extends BaseFeature {

    @Inject
    BattleFatigueFeature(BattleFatigueManager manager, BattleFatigueListener deaths, BattleFatigueMessages messages,
                         FatigueHomeCastListener homeCast, RespawnHoldService respawnHold) {
        listen(deaths, messages, homeCast, respawnHold);
        tick(manager);
    }
}
