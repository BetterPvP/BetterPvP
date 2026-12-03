package me.mykindos.betterpvp.core.scheduler;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * Running the tasks queued on the task scheduler.
 */
public final class TaskSchedulerFeature implements Feature {

    private final TaskListener taskListener;

    @Inject
    TaskSchedulerFeature(TaskListener taskListener) {
        this.taskListener = taskListener;
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(taskListener);
    }
}
