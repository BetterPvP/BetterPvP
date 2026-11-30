package me.mykindos.betterpvp.champions;

import me.mykindos.betterpvp.core.framework.feature.OptionalPlugins;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * Champions starts on servers without the plugins it only adapts to. Building its component must not need their classes.
 */
class ChampionsOptionalPluginsTest {

    @ParameterizedTest
    @ValueSource(strings = {"ModelEngine"})
    void championsBuildsWithoutAnOptionalPlugin(String plugin) {
        assertDoesNotThrow(() -> OptionalPlugins.buildWithout(plugin, "me.mykindos.betterpvp.champions.DaggerChampionsComponent"));
    }

}
