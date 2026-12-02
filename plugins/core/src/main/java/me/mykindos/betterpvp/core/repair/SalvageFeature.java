package me.mykindos.betterpvp.core.repair;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The salvage station item, and salvaging held gear at a placed one.
 */
public final class SalvageFeature implements Feature {

    private final SalvageStation station;
    private final SalvageStationListener listener;

    @Inject
    SalvageFeature(SalvageStation station, SalvageStationListener listener) {
        this.station = station;
        this.listener = listener;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(listener);
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().items(station).build();
    }
}
