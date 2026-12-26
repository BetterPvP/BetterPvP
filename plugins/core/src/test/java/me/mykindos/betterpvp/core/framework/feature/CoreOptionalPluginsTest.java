package me.mykindos.betterpvp.core.framework.feature;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * Core starts on servers without the plugins it only adapts to. Building its component must not need their classes.
 */
class CoreOptionalPluginsTest {

    @ParameterizedTest
    @ValueSource(strings = {"Golem", "Mapper", "ModelEngine", "MythicMobs", "WorldEdit"})
    void coreBuildsWithoutAnOptionalPlugin(String plugin) {
        assertDoesNotThrow(() -> OptionalPlugins.buildWithout(plugin,
                "me.mykindos.betterpvp.core.framework.feature.DaggerCoreComponent"));
    }

}
