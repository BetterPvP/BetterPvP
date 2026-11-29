package me.mykindos.betterpvp.clans;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Set;

import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.unboundHandlers;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every class on Dagger that handles events, ticks or is a command must be reachable from a feature's constructor,
 * or it would never be registered.
 */
class ClansFeatureBindingTest {

    static List<String> daggerPackages() {
        return ClansDaggerPackages.packages();
    }

    @ParameterizedTest
    @MethodSource("daggerPackages")
    void everyListenerTickerAndCommandBelongsToAFeature(String packageName) {
        assertEquals(Set.of(), unboundHandlers(packageName), "Not bound into any feature");
    }

}
