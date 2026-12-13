package me.mykindos.betterpvp.core.scheduler;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Running the tasks queued on the task scheduler.
 */
public final class TaskSchedulerFeature extends BaseFeature {

    @Inject
    TaskSchedulerFeature(TaskListener taskListener) {
        tick(taskListener);
    }
}
