package me.mykindos.betterpvp.core.stats;

import dagger.Provides;
import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;
import org.reflections.scanners.Scanners;

import java.lang.reflect.Modifier;
import java.net.URL;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Core has no classpath scan for leaderboards, so one no feature takes would never be registered. Every concrete
 * leaderboard in core's main sources is a constructor parameter of a feature or a parameter of a module's binding.
 * Works on class names, as the listener and command checks do.
 */
class CoreLeaderboardsFromFeaturesTest {

    private static final String CORE = "me.mykindos.betterpvp.core";

    @Test
    void everyCoreLeaderboardComesFromAFeature() {
        final Reflections reflections = new Reflections(CORE, Scanners.SubTypes, Scanners.ConstructorsAnnotated,
                Scanners.MethodsAnnotated);

        final Set<String> features = reflections.get(Scanners.SubTypes.of(Feature.class));
        final Set<String> taken = new HashSet<>();
        for (String constructor : reflections.get(Scanners.ConstructorsAnnotated.with(Inject.class))) {
            if (features.contains(constructor.substring(0, constructor.indexOf(".<init>(")))) {
                taken.addAll(parameters(constructor));
            }
        }
        reflections.get(Scanners.MethodsAnnotated.with(Provides.class)).forEach(m -> taken.addAll(parameters(m)));

        final Set<String> missing = new TreeSet<>();
        for (String name : reflections.get(Scanners.SubTypes.of(Leaderboard.class))) {
            if (name.startsWith(CORE) && mainSource(name) && concrete(name) && !taken.contains(name)) {
                missing.add(name);
            }
        }
        assertEquals(Set.of(), missing, "Leaderboards no feature registers");
    }

    private static List<String> parameters(String member) {
        final String list = member.substring(member.indexOf('(') + 1, member.lastIndexOf(')'));
        return list.isEmpty() ? List.of() : List.of(list.split(",\\s*"));
    }

    private static boolean mainSource(String name) {
        final URL url = CoreLeaderboardsFromFeaturesTest.class.getClassLoader()
                .getResource(name.replace('.', '/') + ".class");
        return url != null && !url.getPath().contains("/test/");
    }

    private static boolean concrete(String name) {
        if (name.matches(".*\\$\\d.*")) {
            return false;
        }
        try {
            final Class<?> type = Class.forName(name, false, CoreLeaderboardsFromFeaturesTest.class.getClassLoader());
            return !type.isInterface() && !Modifier.isAbstract(type.getModifiers());
        } catch (ClassNotFoundException | LinkageError e) {
            return true;
        }
    }
}
