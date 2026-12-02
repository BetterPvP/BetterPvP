package me.mykindos.betterpvp.core.scheduler;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import org.bukkit.event.Listener;

import java.util.ListIterator;

@Singleton
public class TaskListener implements Listener {

    private final TaskScheduler taskScheduler;

    @Inject
    TaskListener(TaskScheduler taskScheduler) {
        this.taskScheduler = taskScheduler;
    }

    @UpdateEvent
    public void processTasks() {
        ListIterator<BPVPTask> iterator = taskScheduler.getTasks().listIterator();
        while(iterator.hasNext()) {
            BPVPTask task = iterator.next();
            if(System.currentTimeMillis() >= task.getExpiryTime()) {
                iterator.remove();
                continue;
            }

            if(task.getPredicate().test(task.getUuid())) {
                task.getConsumer().accept(task.getUuid());
                iterator.remove();
            }
        }
    }
}
