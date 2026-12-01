package me.mykindos.betterpvp.core.client.achievements.impl;

import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.achievements.category.SubCategory;
import me.mykindos.betterpvp.core.client.achievements.types.loaded.IConfigAchievementLoader;
import me.mykindos.betterpvp.core.utilities.model.NoReflection;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AchievementsModuleTest {

    /**
     * The module lists every achievement and loader in this package, except sub-categories and the ones marked
     * {@code @NoReflection} or {@code @Deprecated}, which other classes build.
     */
    @Test
    void everyAchievementAndLoaderInThisPackageIsListed() {
        final Reflections reflections = new Reflections(AchievementsModule.class.getPackageName());
        final Set<String> found = Stream.concat(reflections.getSubTypesOf(IAchievement.class).stream(),
                        reflections.getSubTypesOf(IConfigAchievementLoader.class).stream())
                .filter(type -> !Modifier.isAbstract(type.getModifiers()) && !type.isInterface())
                .filter(type -> !type.isAnnotationPresent(NoReflection.class) && !type.isAnnotationPresent(SubCategory.class))
                .filter(type -> !type.isAnnotationPresent(Deprecated.class))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> listed = Arrays.stream(AchievementsModule.class.getDeclaredMethods())
                .filter(method -> method.getName().equals("achievements") || method.getName().equals("loaders"))
                .flatMap(method -> Arrays.stream(method.getParameterTypes()))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, listed);
    }

}
