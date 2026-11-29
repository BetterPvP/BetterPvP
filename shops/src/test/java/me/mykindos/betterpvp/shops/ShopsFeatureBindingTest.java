package me.mykindos.betterpvp.shops;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import org.bukkit.event.EventHandler;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;
import org.reflections.scanners.Scanners;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Every class that handles events, ticks or is a command must be reachable from a feature's constructor,
 * or it would never be registered.
 */
class ShopsFeatureBindingTest {

    private static final String PACKAGE = "me.mykindos.betterpvp.shops";

    private final Reflections reflections = new Reflections(PACKAGE,
            Scanners.MethodsAnnotated, Scanners.ConstructorsAnnotated, Scanners.SubTypes);

    @Test
    void everyListenerTickerAndCommandBelongsToAFeature() {
        final Set<String> needed = new TreeSet<>();
        reflections.get(Scanners.MethodsAnnotated.with(EventHandler.class)).forEach(m -> needed.add(declaringClass(m)));
        reflections.get(Scanners.MethodsAnnotated.with(UpdateEvent.class)).forEach(m -> needed.add(declaringClass(m)));
        needed.addAll(reflections.get(Scanners.SubTypes.of(Command.class)));

        final Set<String> features = reflections.get(Scanners.SubTypes.of(Feature.class));
        assertFalse(features.isEmpty(), "No features found");

        final Set<String> reachable = reachableFrom(features);
        needed.removeAll(reachable);
        assertEquals(Set.of(), needed, "Not bound into any feature");
    }

    private Set<String> reachableFrom(Set<String> roots) {
        final Map<String, List<String>> injectedParameters = new HashMap<>();
        for (String constructor : reflections.get(Scanners.ConstructorsAnnotated.with(Inject.class))) {
            final String owner = constructor.substring(0, constructor.indexOf(".<init>("));
            final String parameters = constructor.substring(constructor.indexOf('(') + 1, constructor.lastIndexOf(')'));
            injectedParameters.put(owner, parameters.isEmpty() ? List.of() : List.of(parameters.split(",\\s*")));
        }

        final Set<String> seen = new HashSet<>();
        final Deque<String> queue = new ArrayDeque<>(roots);
        while (!queue.isEmpty()) {
            final String name = queue.pop();
            if (seen.add(name)) {
                injectedParameters.getOrDefault(name, List.of()).stream()
                        .filter(parameter -> parameter.startsWith(PACKAGE))
                        .forEach(queue::add);
            }
        }
        return seen;
    }

    private static String declaringClass(String method) {
        final String owner = method.substring(0, method.indexOf('('));
        return owner.substring(0, owner.lastIndexOf('.'));
    }

}
