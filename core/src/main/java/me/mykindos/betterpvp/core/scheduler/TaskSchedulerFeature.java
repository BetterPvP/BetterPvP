package me.mykindos.betterpvp.core.scheduler;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Running the tasks queued on the task scheduler.
 */
public final class TaskSchedulerFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    TaskSchedulerFeature(TaskListener taskListener) {
        this.listeners = List.of(taskListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
