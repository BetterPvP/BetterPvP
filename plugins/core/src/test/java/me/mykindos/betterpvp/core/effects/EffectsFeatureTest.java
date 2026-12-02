package me.mykindos.betterpvp.core.effects;

import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EffectsFeatureTest {

    /** Nothing scans the effects packages for listeners, so one the feature doesn't take never runs. */
    @Test
    void theFeatureBuildsEveryEffectListener() {
        final String pkg = EffectsFeature.class.getPackageName();
        final Set<String> found = new Reflections(pkg).getSubTypesOf(Listener.class).stream()
                .filter(type -> type.getPackageName().startsWith(pkg))
                .filter(type -> !Modifier.isAbstract(type.getModifiers()) && !type.isInterface())
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> listed = Arrays.stream(EffectsFeature.class.getDeclaredConstructors())
                .flatMap(constructor -> Arrays.stream(constructor.getParameterTypes()))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, listed);
    }

}
