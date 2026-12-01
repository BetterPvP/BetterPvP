package me.mykindos.betterpvp.core.client.achievements.impl;

import me.mykindos.betterpvp.core.client.achievements.types.loaded.IConfigAchievementLoader;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AchievementsModuleTest {

    /**
     * The module lists every achievement loader in this package, except the ones marked {@code @Deprecated}.
     */
    @Test
    void everyLoaderInThisPackageIsListed() {
        final Reflections reflections = new Reflections(AchievementsModule.class.getPackageName());
        final Set<String> found = reflections.getSubTypesOf(IConfigAchievementLoader.class).stream()
                .filter(type -> !Modifier.isAbstract(type.getModifiers()) && !type.isInterface())
                .filter(type -> !type.isAnnotationPresent(Deprecated.class))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> listed = Arrays.stream(AchievementsModule.class.getDeclaredMethods())
                .filter(method -> method.getName().equals("loaders"))
                .flatMap(method -> Arrays.stream(method.getParameterTypes()))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, listed);
    }

}
