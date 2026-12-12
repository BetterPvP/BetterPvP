package me.mykindos.betterpvp.core.client.achievements.impl;

import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.achievements.category.IAchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.category.SubCategory;
import me.mykindos.betterpvp.core.client.achievements.commands.AchievementsCommand;
import me.mykindos.betterpvp.core.client.achievements.listener.AchievementListener;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.achievements.types.loaded.IConfigAchievementLoader;
import me.mykindos.betterpvp.core.utilities.model.NoReflection;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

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
                .filter(AchievementsModuleTest::concrete)
                .filter(type -> !type.isAnnotationPresent(NoReflection.class))
                .filter(type -> !type.isAnnotationPresent(SubCategory.class))
                .filter(type -> !type.isAnnotationPresent(Deprecated.class))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, parameters(IAchievement.class, IConfigAchievementLoader.class));
    }

    @Test
    void everyCoreCategoryAndSubCategoryIsListed() {
        final Set<String> found = new Reflections("me.mykindos.betterpvp.core.client.achievements")
                .getSubTypesOf(IAchievementCategory.class).stream()
                .filter(AchievementsModuleTest::concrete)
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, parameters(IAchievementCategory.class));
    }

    @Test
    void eachSubCategoryIsNestedUnderTheCategoryItNames() throws ReflectiveOperationException {
        final Set<IAchievementCategory> categories = new HashSet<>();
        for (Class<?> type : listed(IAchievementCategory.class)) {
            final Constructor<?> constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            categories.add((IAchievementCategory) constructor.newInstance());
        }

        new AchievementsFeature(Set.of(), Set.of(), categories, mock(AchievementListener.class),
                mock(AchievementsCommand.class), mock(AchievementManager.class));

        for (IAchievementCategory category : categories) {
            final SubCategory sub = category.getClass().getAnnotation(SubCategory.class);
            if (sub == null) {
                continue;
            }
            final IAchievementCategory parent = categories.stream()
                    .filter(sub.value()::isInstance)
                    .findFirst()
                    .orElseThrow();
            assertEquals(parent.getNamespacedKey(), category.getParent(), category.getClass().getSimpleName());
            assertTrue(parent.getChildren().contains(category), category.getClass().getSimpleName());
        }
    }

    private static boolean concrete(Class<?> type) {
        return !Modifier.isAbstract(type.getModifiers()) && !type.isInterface();
    }

    private static Set<Class<?>> listed(Class<?>... boundTypes) {
        final Set<Class<?>> types = Set.of(boundTypes);
        return Arrays.stream(AchievementsModule.class.getDeclaredMethods())
                .filter(method -> !method.isSynthetic() && types.contains(method.getReturnType()))
                .map(method -> method.getParameterTypes()[0])
                .collect(Collectors.toSet());
    }

    private static Set<String> parameters(Class<?>... boundTypes) {
        return listed(boundTypes).stream().map(Class::getName).collect(Collectors.toCollection(TreeSet::new));
    }

}
