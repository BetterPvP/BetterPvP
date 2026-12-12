package me.mykindos.betterpvp.clans.tips;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.tips.Tip;

import java.util.Set;

/**
 * The clan tips {@link ClanTipsModule} binds, and the listener that offers the ones that fit a player's clan.
 */
public final class ClanTipsFeature extends BaseFeature {

    @Inject
    ClanTipsFeature(ClanTipListener tipListener, Set<Tip> tips) {
        listen(tipListener);
        provide().tips(tips);
    }

}
