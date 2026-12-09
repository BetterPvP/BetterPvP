package me.mykindos.betterpvp.champions.tips;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.tips.Tip;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * Tips about roles and weapons: those {@link ChampionsTipsModule} binds.
 */
public final class TipsFeature implements Feature {

    private final List<Listener> listeners;
    private final Set<Tip> tips;

    @Inject
    TipsFeature(ChampionsTipListener championsTipListener, Set<Tip> tips) {
        this.listeners = List.of(championsTipListener);
        this.tips = tips;
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder()
                .tips(tips.toArray(Tip[]::new))
                .build();
    }

}
