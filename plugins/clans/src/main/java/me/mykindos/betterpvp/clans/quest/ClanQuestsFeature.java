package me.mykindos.betterpvp.clans.quest;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Quest conditions and scopes that depend on a player's clan.
 */
public final class ClanQuestsFeature extends BaseFeature {

    @Inject
    ClanQuestsFeature(QuestClansBridge bridge) {
        listen(bridge);
    }

}
