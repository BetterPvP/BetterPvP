package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Provides;
import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;
import org.reflections.scanners.Scanners;

import java.lang.reflect.Modifier;
import java.net.URL;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Core has no classpath scan for listeners or reload hooks, so a listener or reloadable that no feature takes would
 * never be registered or reloaded. Every concrete listener with an event handler, every class that ticks, and every
 * concrete reloadable in core's main sources is a constructor parameter of a feature or a parameter of a module's
 * binding, apart from the few named here that register themselves.
 * <p>
 * Works on class names, as {@link FeatureChecks} does, so listeners for optional plugins that aren't on the test
 * classpath don't have to load.
 */
class CoreListenersFromFeaturesTest {

    private static final String CORE = "me.mykindos.betterpvp.core";

    /** Register themselves with Bukkit when they are built, so no feature needs to hand them over. */
    private static final Map<String, String> SELF_REGISTERED = Map.of(
            CORE + ".inventory.InvUI", "registers its listener in setPlugin",
            CORE + ".inventory.window.WindowManager", "registers its listener when InvUI starts it",
            CORE + ".item.impl.ability.EndlessQuiverAbility", "registers its listener in its constructor");

    @Test
    void everyCoreListenerAndReloadableComesFromAFeature() {
        final Reflections reflections = new Reflections(CORE, Scanners.MethodsAnnotated, Scanners.SubTypes,
                Scanners.ConstructorsAnnotated);

        final Set<String> needed = new HashSet<>();
        reflections.get(Scanners.MethodsAnnotated.with(EventHandler.class)).forEach(m -> needed.add(owner(m)));
        needed.removeIf(name -> !reflections.get(Scanners.SubTypes.of(Listener.class)).contains(name));
        // A ticker needs no Listener, only a feature that hands it over
        reflections.get(Scanners.MethodsAnnotated.with(UpdateEvent.class)).forEach(m -> needed.add(owner(m)));
        needed.addAll(reflections.get(Scanners.SubTypes.of(Reloadable.class)));

        final Set<String> features = reflections.get(Scanners.SubTypes.of(Feature.class));
        final Set<String> handedOver = new HashSet<>();
        for (String constructor : reflections.get(Scanners.ConstructorsAnnotated.with(Inject.class))) {
            if (features.contains(constructor.substring(0, constructor.indexOf(".<init>(")))) {
                handedOver.addAll(parameters(constructor));
            }
        }
        reflections.get(Scanners.MethodsAnnotated.with(Provides.class)).forEach(m -> handedOver.addAll(parameters(m)));
        reflections.get(Scanners.MethodsAnnotated.with(Binds.class)).forEach(m -> handedOver.addAll(parameters(m)));

        final Set<String> missing = new TreeSet<>();
        for (String name : needed) {
            if (name.startsWith(CORE) && mainSource(name) && concrete(name) && !handedOver.contains(name)
                    && !SELF_REGISTERED.containsKey(name)) {
                missing.add(name);
            }
        }
        assertEquals(Set.of(), missing, "Listeners and reloadables no feature registers");
    }

    private static String owner(String method) {
        final String beforeParameters = method.substring(0, method.indexOf('('));
        return beforeParameters.substring(0, beforeParameters.lastIndexOf('.'));
    }

    private static List<String> parameters(String member) {
        final String list = member.substring(member.indexOf('(') + 1, member.lastIndexOf(')'));
        return list.isEmpty() ? List.of() : List.of(list.split(",\\s*"));
    }

    private static boolean mainSource(String name) {
        final URL url = CoreListenersFromFeaturesTest.class.getClassLoader()
                .getResource(name.replace('.', '/') + ".class");
        return url != null && !url.getPath().contains("/test/");
    }

    /** Abstract classes, interfaces and anonymous or local classes are never built on their own. */
    private static boolean concrete(String name) {
        if (name.matches(".*\\$\\d.*")) {
            return false;
        }
        try {
            final Class<?> type = Class.forName(name, false, CoreListenersFromFeaturesTest.class.getClassLoader());
            return !type.isInterface() && !Modifier.isAbstract(type.getModifiers());
        } catch (ClassNotFoundException | LinkageError e) {
            // A class for an optional plugin that isn't on the test classpath: judge it by its name alone
            return true;
        }
    }
}
