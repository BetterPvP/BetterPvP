package me.mykindos.betterpvp.shops;

import me.mykindos.betterpvp.core.framework.feature.OptionalPlugins;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * Shops starts on servers without the plugins it only adapts to. Building its component must not need their classes.
 */
class ShopsOptionalPluginsTest {

    @ParameterizedTest
    @ValueSource(strings = {"Mapper", "ModelEngine"})
    void shopsBuildsWithoutAnOptionalPlugin(String plugin) {
        assertDoesNotThrow(() -> OptionalPlugins.buildWithout(plugin, "me.mykindos.betterpvp.shops.DaggerShopsComponent"));
    }

}
