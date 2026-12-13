package me.mykindos.betterpvp.core.tracking;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.tracking.command.HeatmapCommand;
import me.mykindos.betterpvp.core.tracking.listeners.ActivityTrackingListener;

/**
 * Where players spend their time and fight, sampled into a heatmap staff can look at.
 */
public final class ActivityTrackingFeature extends BaseFeature {

    @Inject
    ActivityTrackingFeature(ActivityTrackingListener activityTrackingListener, HeatmapCommand heatmapCommand) {
        listen(activityTrackingListener);
        command(heatmapCommand);
    }
}
