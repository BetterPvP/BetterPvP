package me.mykindos.betterpvp.champions.tips;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.tips.Tip;

import java.util.Set;

/**
 * Tips about roles and weapons: those {@link ChampionsTipsModule} binds.
 */
public final class TipsFeature extends BaseFeature {

    @Inject
    TipsFeature(ChampionsTipListener championsTipListener, Set<Tip> tips) {
        listen(championsTipListener);
        provide().tips(tips);
    }

}
