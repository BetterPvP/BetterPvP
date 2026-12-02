package me.mykindos.betterpvp.core.tracking;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.tracking.command.HeatmapCommand;
import me.mykindos.betterpvp.core.tracking.listeners.ActivityTrackingListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Where players spend their time and fight, sampled into a heatmap staff can look at.
 */
public final class ActivityTrackingFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;

    @Inject
    ActivityTrackingFeature(ActivityTrackingListener activityTrackingListener, HeatmapCommand heatmapCommand) {
        this.listeners = List.of(activityTrackingListener);
        this.commands = List.of(heatmapCommand);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }
}
