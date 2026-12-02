package me.mykindos.betterpvp.core.framework.updater;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Bukkit;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@CustomLog
@Singleton
public class UpdateEventExecutor {

    private final Core core;
    private final TypedConfig<UpdaterConfig> updaterConfig;

    public Map<Long, Integer> lastRunTimers = new HashMap<>();
    public List<UpdateEventContainer> updateEvents = new ArrayList<>();

    @Inject
    public UpdateEventExecutor(Core core, TypedConfig<UpdaterConfig> updaterConfig) {
        this.core = core;
        this.updaterConfig = updaterConfig;
    }

    public void initialize() {
        UtilServer.runTaskTimer(core, this::executeUpdateEvents, 0, 1);
    }

    public void loadPlugin(BPvPPlugin plugin) {
        plugin.getListeners().forEach(this::register);
        sort();
    }

    /**
     * Schedules the {@link UpdateEvent} methods of any object. Call {@link #sort()} once a batch is registered.
     * <p>
     * An object registered again keeps its one schedule. Features register their listeners here, and
     * {@link #loadPlugin} then registers every listener the plugin holds, those included.
     */
    public void register(Object target) {
        for (var method : target.getClass().getMethods()) {
            var updateEvent = method.getAnnotation(UpdateEvent.class);
            if (updateEvent != null && !isRegistered(target, method)) {
                updateEvents.add(new UpdateEventContainer(target, method, updateEvent));
            }
        }
    }

    private boolean isRegistered(Object target, Method method) {
        return updateEvents.stream()
                .anyMatch(entry -> entry.getInstance() == target && entry.getMethod().equals(method));
    }

    public void sort() {
        Collections.sort(updateEvents);
    }

    private void executeUpdateEvents() {

        var updateTimers = new HashMap<Long, Integer>();
        int currentTick = Bukkit.getCurrentTick();
        final boolean allowRollover = updaterConfig.get().isAllowRollover();

        for(var entry : updateEvents) {
            var event = entry.getUpdateEvent();
            int tickDelay = (int) event.delay() / 50;
            Integer lastRunTick = lastRunTimers.get(event.delay());
            if (lastRunTick != null) {
                if (lastRunTick <= currentTick) {
                    callUpdater(event, entry.getMethod(), entry.getInstance());

                    // Depending on server performance, an update event running every tick may skip an interval.
                    // Rollover lets the event carry on into the next interval.
                    if (allowRollover) {
                        updateTimers.put(event.delay(), currentTick + tickDelay);
                    } else {
                        if (!updateTimers.containsKey(event.delay())) {
                            updateTimers.put(event.delay(), currentTick + tickDelay);
                        }
                    }
                }
            } else {
                lastRunTimers.put(event.delay(), currentTick + tickDelay);
            }
        }

        lastRunTimers.putAll(updateTimers);
    }


    private void callUpdater(UpdateEvent updateEvent, Method method, Object obj) {
        UtilServer.runTask(core, updateEvent.isAsync(), () -> executeMethod(method, obj));

    }

    private void executeMethod(Method method, Object obj) {
        try {
            method.invoke(obj);
        } catch (Exception e) {
            log.error("Could not execute updater {} in {}", method.getName(), method.getDeclaringClass().getName(), e).submit();
            if(e.getCause() != null) {
                log.error("Caused by ", e.getCause()).submit();
            }
        }
    }
}
