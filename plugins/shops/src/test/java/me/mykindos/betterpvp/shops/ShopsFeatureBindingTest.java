package me.mykindos.betterpvp.shops;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.foreignSingletonCopies;
import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.unboundHandlers;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every class that handles events, ticks or is a command must be reachable from a feature's constructor,
 * or it would never be registered.
 */
class ShopsFeatureBindingTest {

    @Test
    void everyListenerTickerAndCommandBelongsToAFeature() {
        assertEquals(Set.of(), unboundHandlers("me.mykindos.betterpvp.shops"), "Not bound into any feature");
    }

    @Test
    void noSingletonOfAnotherPluginIsCopied() {
        assertEquals(Set.of(), foreignSingletonCopies(ShopsComponent.class),
                "Injected but not offered by a component dependency, so this component builds its own copy");
    }

}
