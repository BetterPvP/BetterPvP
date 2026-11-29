package me.mykindos.betterpvp.core.framework.feature;

import jakarta.inject.Provider;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.command.loader.CommandLoader;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.adapter.Adapters;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.listener.loader.ListenerLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Builds and registers the features of one plugin that belong on this server. A feature that is skipped is
 * never constructed, so none of its objects exist here.
 */
@CustomLog
public final class FeatureRegistry {

    private final BPvPPlugin plugin;
    private final CommandLoader commandLoader;
    private final UpdateEventExecutor updateEventExecutor;
    private final Adapters adapters;
    private final List<Feature> enabled = new ArrayList<>();

    public FeatureRegistry(BPvPPlugin plugin, CommandLoader commandLoader, UpdateEventExecutor updateEventExecutor) {
        this.plugin = plugin;
        this.commandLoader = commandLoader;
        this.updateEventExecutor = updateEventExecutor;
        this.adapters = new Adapters(plugin);
    }

    public void enable(Map<Class<?>, Provider<Feature>> features) {
        final RoleGate gate = RoleGate.current();
        for (Map.Entry<Class<?>, Provider<Feature>> entry : features.entrySet()) {
            final Class<?> type = entry.getKey();
            if (!gate.allows(type) || !adapters.hasDependencies(type)) {
                log.info("Skipped feature {} on this server", type.getSimpleName()).submit();
                continue;
            }

            final Feature feature = entry.getValue().get();
            feature.listeners().forEach(listener -> {
                ListenerLoader.register(plugin, listener);
                updateEventExecutor.register(listener);
            });
            feature.tickers().forEach(updateEventExecutor::register);
            feature.commands().forEach(commandLoader::load);
            feature.enable();
            enabled.add(feature);
        }
        updateEventExecutor.sort();
        log.info("Enabled {} of {} features for {}", enabled.size(), features.size(), plugin.getName()).submit();
    }

    public void disable() {
        enabled.forEach(Feature::disable);
        enabled.clear();
    }

}
