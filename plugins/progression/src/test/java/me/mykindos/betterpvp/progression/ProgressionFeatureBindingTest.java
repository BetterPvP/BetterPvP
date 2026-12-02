package me.mykindos.betterpvp.progression;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.stats.Leaderboard;
import me.mykindos.betterpvp.core.tips.Tip;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.progression.profession.skill.NodeId;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNodesModule;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.foreignSingletonCopies;
import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.unboundHandlers;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Everything Progression registers must be reachable from a feature or the node module, or it would never be
 * registered.
 */
class ProgressionFeatureBindingTest {

    private static final String PACKAGE = "me.mykindos.betterpvp.progression";

    @Test
    void everyListenerCommandLeaderboardTipAndReloadableBelongsToAFeature() {
        assertEquals(Set.of(), unboundHandlers(PACKAGE, Leaderboard.class, Tip.class, Reloadable.class),
                "Not bound into any feature");
    }

    @Test
    void everyItemBelongsToAFeature() {
        final Set<String> items = new Reflections(PACKAGE).getTypesAnnotatedWith(ItemKey.class).stream()
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> inFeatures = new TreeSet<>();
        for (Class<?> feature : new Reflections(PACKAGE).getSubTypesOf(Feature.class)) {
            Arrays.stream(feature.getDeclaredConstructors())
                    .filter(constructor -> constructor.isAnnotationPresent(Inject.class))
                    .flatMap(constructor -> Arrays.stream(constructor.getParameterTypes()))
                    .forEach(type -> inFeatures.add(type.getName()));
        }
        items.removeAll(inFeatures);
        assertEquals(Set.of(), items, "Items no feature registers");
    }

    @Test
    void everySkillAndAttributeIsInTheNodeModule() {
        final Set<String> nodes = new Reflections(PACKAGE).getTypesAnnotatedWith(NodeId.class).stream()
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> bound = new TreeSet<>();
        for (Method method : ProfessionNodesModule.class.getDeclaredMethods()) {
            // JaCoCo adds a synthetic method to the interface when coverage is on
            if (method.isSynthetic()) {
                continue;
            }
            Arrays.stream(method.getParameterTypes()).forEach(type -> bound.add(type.getName()));
        }
        assertEquals(nodes, bound);
    }

    @Test
    void noSingletonOfAnotherPluginIsCopied() {
        assertEquals(Set.of(), foreignSingletonCopies(ProgressionComponent.class),
                "Injected but not offered by a component dependency, so this component builds its own copy");
    }

}
