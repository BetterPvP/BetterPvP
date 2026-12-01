package me.mykindos.betterpvp.core.framework.startup;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/** Logs what each BetterPvP plugin registered once the server has started. See {@link StartupSummary}. */
public final class StartupSummaryFeature implements Feature {

    private final StartupSummary summary;

    @Inject
    StartupSummaryFeature(StartupSummary summary) {
        this.summary = summary;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(summary);
    }
}
