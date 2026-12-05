package me.mykindos.betterpvp.champions.item.augment;

import dagger.Component;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.ChampionsComponent;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every augment Champions' modules contribute, for tests that need the catalogue without booting the plugin. It walks
 * the modules {@link ChampionsComponent} includes and calls each {@code @Provides} method that adds to the
 * {@code Set<SkillAugment>}, so a class's new augments module is found once its class module includes it. Each call
 * builds fresh augments, which a test may change.
 * <p>
 * {@code SkillAugmentRegistryTest} checks that the real component registers exactly these.
 */
public final class AugmentCatalogue {

    private AugmentCatalogue() {
    }

    /**
     * @return a fresh copy of every augment, in the order the registry registers them
     */
    public static List<SkillAugment> all() {
        final List<SkillAugment> augments = new ArrayList<>();
        for (Method method : providers()) {
            augments.addAll(invoke(method));
        }
        augments.sort(SkillAugmentRegistry.ORDER);
        return augments;
    }

    /**
     * @return a fresh copy of every augment, by id
     */
    public static Map<String, SkillAugment> byId() {
        final Map<String, SkillAugment> augments = new LinkedHashMap<>();
        all().forEach(augment -> augments.put(augment.getId(), augment));
        return augments;
    }

    /**
     * @return the {@code @Provides} methods that add augments to the set, on every module the component includes
     */
    static List<Method> providers() {
        final Deque<Class<?>> modules = new ArrayDeque<>(
                List.of(ChampionsComponent.class.getAnnotation(Component.class).modules()));
        final Set<Class<?>> seen = new HashSet<>();
        final List<Method> providers = new ArrayList<>();
        while (!modules.isEmpty()) {
            final Class<?> module = modules.pop();
            if (!seen.add(module)) {
                continue;
            }
            modules.addAll(List.of(module.getAnnotation(dagger.Module.class).includes()));
            for (Method method : module.getDeclaredMethods()) {
                if (method.isAnnotationPresent(Provides.class) && contributesAugments(method)) {
                    providers.add(method);
                }
            }
        }
        return providers;
    }

    private static boolean contributesAugments(Method method) {
        if (method.isAnnotationPresent(IntoSet.class)) {
            return method.getReturnType() == SkillAugment.class;
        }
        if (method.isAnnotationPresent(ElementsIntoSet.class)) {
            final Type type = method.getGenericReturnType();
            return type instanceof ParameterizedType set
                    && set.getActualTypeArguments()[0] == SkillAugment.class;
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static Collection<SkillAugment> invoke(Method method) {
        if (!Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 0) {
            throw new AssertionError(method + " must be static and take nothing, so tests can build the catalogue");
        }
        try {
            method.setAccessible(true);
            final Object result = method.invoke(null);
            return method.isAnnotationPresent(IntoSet.class) ? List.of((SkillAugment) result)
                    : (Collection<SkillAugment>) result;
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new AssertionError("Couldn't build the augments of " + method, e);
        }
    }
}
