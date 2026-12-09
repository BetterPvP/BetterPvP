package me.mykindos.betterpvp.clans.tips;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.tips.Tip;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * The clan tips {@link ClanTipsModule} binds, and the listener that offers the ones that fit a player's clan.
 */
public final class ClanTipsFeature implements Feature {

    private final List<Listener> listeners;
    private final Set<Tip> tips;

    @Inject
    ClanTipsFeature(ClanTipListener tipListener, Set<Tip> tips) {
        this.listeners = List.of(tipListener);
        this.tips = tips;
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().tips(tips.toArray(Tip[]::new)).build();
    }

}
