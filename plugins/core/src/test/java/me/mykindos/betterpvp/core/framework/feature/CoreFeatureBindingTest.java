package me.mykindos.betterpvp.core.framework.feature;

import dagger.Component;
import dagger.Module;
import me.mykindos.betterpvp.adaptercheck.AdaptedHelper;
import me.mykindos.betterpvp.configcheck.CombatConfig;
import me.mykindos.betterpvp.rolecheck.RedundantlyEverywhere;
import me.mykindos.betterpvp.scopecheck.ScopeCheckFeature;
import me.mykindos.betterpvp.scopecheck.UnscopedListener;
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

    @Test
    void everyClassACoreFeatureRegistersIsASingleton() {
        final Set<Class<?>> features = componentModules().stream()
                .flatMap(module -> FeatureChecks.featuresIn(module).stream())
                .collect(Collectors.toSet());
        assertEquals(Set.of(), FeatureChecks.unscopedRegistrations(features));
    }

    @Test
    void theScopeCheckFindsAnUnscopedListener() {
        assertEquals(Set.of(UnscopedListener.class.getName()),
                FeatureChecks.unscopedRegistrations(Set.of(ScopeCheckFeature.class)));
    }

    @Test
    void everyListenerACoreFeatureRegistersHandlesAnEvent() {
        final Set<Class<?>> features = componentModules().stream()
                .flatMap(module -> FeatureChecks.featuresIn(module).stream())
                .collect(Collectors.toSet());
        assertEquals(Set.of(), FeatureChecks.listenersWithoutHandlers(features));
    }

    @Test
    void theListenerCheckFindsOneWithoutHandlers() {
        assertEquals(Set.of(UnscopedListener.class.getName()),
                FeatureChecks.listenersWithoutHandlers(Set.of(ScopeCheckFeature.class)));
    }

    /** A class name, or a package name for its {@code package-info}, declared in core's main sources. */
    private static boolean declaredInMainSources(String name) {
        try {
            return inMainSources(Class.forName(name));
        } catch (ClassNotFoundException e) {
            try {
                return inMainSources(Class.forName(name + ".package-info"));
            } catch (ClassNotFoundException missing) {
                throw new IllegalStateException(missing);
            }
        }
    }

    private static Class<?> load(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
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

    @Test
    void noCoreDeclarationSpellsOutEveryRole() {
        final Set<String> inMain = FeatureChecks.everyRoleSpelledOut("me.mykindos.betterpvp.core").stream()
                .filter(CoreFeatureBindingTest::declaredInMainSources)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(Set.of(), inMain);
    }

    @Test
    void onlyCoreFeaturesCarryPluginAdapters() {
        final Set<String> inMain = FeatureChecks.adaptersOffFeatures("me.mykindos.betterpvp.core").stream()
                .filter(name -> inMainSources(load(name)))
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(Set.of(), inMain);
    }

    @Test
    void theRoleCheckFindsEveryRoleSpelledOutButNotAWidening() {
        assertEquals(Set.of("me.mykindos.betterpvp.rolecheck", RedundantlyEverywhere.class.getName()),
                FeatureChecks.everyRoleSpelledOut("me.mykindos.betterpvp.rolecheck"));
    }

    @Test
    void theAdapterCheckFindsOneOffAFeature() {
        assertEquals(Set.of(AdaptedHelper.class.getName()),
                FeatureChecks.adaptersOffFeatures("me.mykindos.betterpvp.adaptercheck"));
    }

    @Test
    void theConfigNameCheckFindsOneNamedLikeCores() {
        assertEquals(Set.of(CombatConfig.class.getName()),
                FeatureChecks.configsNamedLikeCores("me.mykindos.betterpvp.configcheck"));
    }
}
