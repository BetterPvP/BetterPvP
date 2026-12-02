package me.mykindos.betterpvp.core.framework.feature;

import dagger.Component;
import dagger.Module;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CoreFeatureBindingTest {

    /**
     * A feature class that no lane module binds is never built, and nothing else notices: core still compiles and
     * starts, and only what the feature registers goes missing.
     */
    @Test
    void everyCoreFeatureIsBoundInALaneModule() {
        final Set<String> declared = new Reflections("me.mykindos.betterpvp.core").getSubTypesOf(Feature.class).stream()
                .filter(type -> !type.isInterface() && !Modifier.isAbstract(type.getModifiers()))
                .filter(CoreFeatureBindingTest::inMainSources)
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> bound = componentModules().stream()
                .flatMap(module -> FeatureChecks.featuresIn(module).stream())
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(declared, bound);
    }

    /** Features the tests declare for themselves are not core's. */
    private static boolean inMainSources(Class<?> type) {
        return !type.getProtectionDomain().getCodeSource().getLocation().getPath().contains("/test/");
    }

    private static List<Class<?>> componentModules() {
        final List<Class<?>> modules = new ArrayList<>();
        final Deque<Class<?>> pending = new ArrayDeque<>(
                List.of(CoreComponent.class.getAnnotation(Component.class).modules()));
        while (!pending.isEmpty()) {
            final Class<?> module = pending.poll();
            if (!modules.contains(module)) {
                modules.add(module);
                pending.addAll(List.of(module.getAnnotation(Module.class).includes()));
            }
        }
        return modules;
    }

    /**
     * Items are carried between servers, so every core feature that registers one runs on every role.
     */
    @Test
    void everyCoreFeatureRegisteringItemsRunsOnEveryRole() {
        final List<Class<?>> features = componentModules().stream()
                .flatMap(module -> FeatureChecks.featuresIn(module).stream())
                .toList();
        assertEquals(Set.of(), FeatureChecks.itemFeaturesNotOnEveryRole(features));
    }

}
