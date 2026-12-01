package me.mykindos.betterpvp.core.combat;

import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapters;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CombatFeatureTest {

    /**
     * Nothing scans the combat packages for listeners other than the plugin-gated adapters, so a listener the feature
     * doesn't take never runs.
     */
    @Test
    void theFeatureBuildsEveryCombatListenerThatNeedsNoOtherPlugin() {
        final String pkg = CombatFeature.class.getPackageName();
        final Set<String> found = new Reflections(pkg).getSubTypesOf(Listener.class).stream()
                .filter(type -> type.getPackageName().startsWith(pkg))
                .filter(type -> !Modifier.isAbstract(type.getModifiers()) && !type.isInterface())
                .filter(type -> !type.isAnnotationPresent(PluginAdapter.class)
                        && !type.isAnnotationPresent(PluginAdapters.class))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> listed = Arrays.stream(CombatFeature.class.getDeclaredConstructors())
                .flatMap(constructor -> Arrays.stream(constructor.getParameterTypes()))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, listed);
    }

}
