package me.mykindos.betterpvp.clans;

import jakarta.inject.Provider;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.command.loader.CommandLoader;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.adapter.Adapters;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureRegistry;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventContainer;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutorFixture;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.exception.UnimplementedOperationException;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Features schedule their listeners' update methods as they enable, and the plugin then schedules every listener it
 * holds. Each update method of Clans' real features must still run once per interval, not once per path.
 */
class UpdateEventsScheduledOnceTest {

    @Test
    void everyUpdateMethodOfEveryFeatureIsScheduledOnce() {
        final UpdateEventExecutor executor = UpdateEventExecutorFixture.create(mock(Core.class), mock(TypedConfig.class));
        try (PluginHarness<Clans, ClansComponent> harness = ClansHarness.boot(
                ClansHarness.builder().service(UpdateEventExecutor.class, executor))) {
            final Map<Class<?>, Provider<Feature>> buildable = new HashMap<>();
            final TreeSet<String> unbuildable = new TreeSet<>();
            final Adapters gates = new Adapters(harness.getPlugin());
            harness.getComponent().features().forEach((type, feature) -> {
                // Enabling skips these too, since the plugins they need aren't installed here
                if (!RoleGate.current().allows(type) || !gates.hasDependencies(type)) {
                    return;
                }
                try {
                    feature.get();
                    buildable.put(type, feature);
                } catch (UnimplementedOperationException e) {
                    // MockBukkit can't run everything a feature's constructor does, such as hover text from an item
                    unbuildable.add(type.getSimpleName());
                }
            });
            final FeatureRegistry registry = new FeatureRegistry(harness.getPlugin(),
                    new CommandLoader(harness.getPlugin(), harness.getServices().commandManager(),
                            harness.getServices().clientManager()),
                    harness.getServices());

            // As Clans' enable does: its features, then every listener the plugin holds
            registry.enable(buildable);
            executor.loadPlugin(harness.getPlugin());

            final Map<String, Long> scheduled = executor.updateEvents.stream()
                    .collect(Collectors.groupingBy(UpdateEventsScheduledOnceTest::name, Collectors.counting()));
            assertTrue(scheduled.size() > 20, "Clans' features schedule their update methods, skipped " + unbuildable);
            assertEquals(Map.of(), scheduled.entrySet().stream()
                    .filter(entry -> entry.getValue() > 1)
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
        }
    }

    private static String name(UpdateEventContainer entry) {
        return entry.getInstance().getClass().getName() + "#" + entry.getMethod().getName() + "@"
                + Integer.toHexString(System.identityHashCode(entry.getInstance()));
    }

}
