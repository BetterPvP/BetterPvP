package me.mykindos.betterpvp.game;

import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.game.framework.match.MatchScope;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.unboundHandlers;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every class that handles events or is a command must be reachable from a feature or a match, or it would never
 * be registered.
 */
class GameFeatureBindingTest {

    private static final Set<Class<?>> MATCH_MODULES = Set.of(
            classNamed("me.mykindos.betterpvp.game.impl.ctf.CtfMatchModule"),
            classNamed("me.mykindos.betterpvp.game.impl.domination.DominationMatchModule"));

    // PowerupManager builds and registers it for each match
    private static final String BUILT_BY_POWERUPS = "me.mykindos.betterpvp.game.framework.module.powerup.PowerupListener";

    @Test
    void everyListenerAndCommandBelongsToAFeatureOrAMatch() {
        final Set<String> unbound = unboundHandlers("me.mykindos.betterpvp.game");
        unbound.removeAll(matchListeners().stream().map(Class::getName).collect(Collectors.toSet()));
        unbound.remove(BUILT_BY_POWERUPS);
        assertEquals(Set.of(), unbound, "Not bound into any feature or match");
    }

    // A match listener that outlived its match would keep the old match's state
    @Test
    void matchListenersLiveForOneMatch() {
        final Set<String> unscoped = matchListeners().stream()
                .filter(type -> !type.isAnnotationPresent(MatchScope.class))
                .map(Class::getSimpleName)
                .collect(Collectors.toSet());
        assertEquals(Set.of(), unscoped, "Not @MatchScope");
    }

    private static Set<Class<?>> matchListeners() {
        return MATCH_MODULES.stream()
                .flatMap(module -> Arrays.stream(module.getDeclaredMethods()))
                .filter(method -> method.isAnnotationPresent(IntoSet.class))
                .map(Method::getParameterTypes)
                .map(parameters -> parameters[0])
                .collect(Collectors.toSet());
    }

    // The modules are package-private, so the test names them
    private static Class<?> classNamed(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

}
