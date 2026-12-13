package me.mykindos.betterpvp.clans;

import me.mykindos.betterpvp.core.tips.Tip;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.foreignSingletonCopies;
import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.unboundHandlers;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every Clans class that handles events, ticks or is a command must be reachable from a feature's constructor, or it
 * would never be registered. Clans builds everything with Dagger, so the whole plugin is checked.
 */
class ClansFeatureBindingTest {

    @Test
    void everyListenerTickerAndCommandBelongsToAFeature() {
        assertEquals(Set.of(), unboundHandlers(getClass().getPackageName(), Tip.class), "Not bound into any feature");
    }

    @Test
    void noSingletonOfAnotherPluginIsCopied() {
        assertEquals(Set.of(), foreignSingletonCopies(ClansComponent.class),
                "Injected but not offered by a component dependency, so this component builds its own copy");
    }

}
