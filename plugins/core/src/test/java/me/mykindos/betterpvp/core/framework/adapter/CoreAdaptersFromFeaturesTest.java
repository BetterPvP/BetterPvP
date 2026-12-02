package me.mykindos.betterpvp.core.framework.adapter;

import dagger.Provides;
import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;
import org.reflections.scanners.Scanners;

import java.net.URL;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Core has no scan that builds {@code @PluginAdapter} classes at startup, so one that does its work when it is built
 * (registering packet listeners, say) only runs if a feature builds it, directly or through the services it injects.
 * Every such class in core's main sources is reachable from a feature, apart from the ones named here that another
 * plugin builds. Works on class names, so classes for optional plugins don't have to load.
 */
class CoreAdaptersFromFeaturesTest {

    private static final String CORE = "me.mykindos.betterpvp.core";

    /** Built by another plugin's component when that plugin needs it. */
    private static final Map<String, String> BUILT_ELSEWHERE = Map.of(
            CORE + ".item.impl.ability.EndlessQuiverAbility", "Champions' Ivybolt");

    @Test
    void everyCorePluginAdapterIsBuiltByAFeature() {
        final Reflections reflections = new Reflections(CORE, Scanners.SubTypes, Scanners.TypesAnnotated,
                Scanners.ConstructorsAnnotated, Scanners.MethodsAnnotated);

        final Set<String> features = reflections.get(Scanners.SubTypes.of(Feature.class));
        final Set<String> adapters = new TreeSet<>(reflections.get(Scanners.TypesAnnotated.with(PluginAdapter.class)));
        adapters.addAll(reflections.get(Scanners.TypesAnnotated.with(PluginAdapters.class)));
        adapters.removeIf(name -> !name.startsWith(CORE) || features.contains(name) || !mainSource(name));

        final Map<String, List<String>> injected = new HashMap<>();
        for (String constructor : reflections.get(Scanners.ConstructorsAnnotated.with(Inject.class))) {
            injected.put(constructor.substring(0, constructor.indexOf(".<init>(")), parameters(constructor));
        }
        final Set<String> start = new HashSet<>(features);
        reflections.get(Scanners.MethodsAnnotated.with(Provides.class)).forEach(m -> start.addAll(parameters(m)));

        final Set<String> reached = new HashSet<>();
        final Deque<String> queue = new ArrayDeque<>(start);
        while (!queue.isEmpty()) {
            final String name = queue.pop();
            if (reached.add(name)) {
                queue.addAll(injected.getOrDefault(name, List.of()));
            }
        }

        adapters.removeAll(reached);
        adapters.removeAll(BUILT_ELSEWHERE.keySet());
        assertEquals(Set.of(), adapters, "Plugin adapters no feature builds");
    }

    private static List<String> parameters(String member) {
        final String list = member.substring(member.indexOf('(') + 1, member.lastIndexOf(')'));
        return list.isEmpty() ? List.of() : List.of(list.split(",\\s*"));
    }

    private static boolean mainSource(String name) {
        final URL url = CoreAdaptersFromFeaturesTest.class.getClassLoader()
                .getResource(name.replace('.', '/') + ".class");
        return url != null && !url.getPath().contains("/test/");
    }
}
