package me.mykindos.betterpvp.clans;

import me.mykindos.betterpvp.core.framework.feature.OptionalPlugins;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * Clans starts on servers without the plugins it only adapts to. Building its component must not need their classes.
 */
class ClansOptionalPluginsTest {

    @ParameterizedTest
    @ValueSource(strings = {"Champions", "Mapper", "ModelEngine", "Progression", "Shops"})
    void clansBuildsWithoutAnOptionalPlugin(String plugin) {
        assertDoesNotThrow(() -> OptionalPlugins.buildWithout(plugin, "me.mykindos.betterpvp.clans.DaggerClansComponent"));
    }

}
