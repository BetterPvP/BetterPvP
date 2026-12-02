package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.Core;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Plugins reach core through {@link CoreServices} only. Core's own provisions stay with Core, so a plugin that needs
 * one has to ask for it to be offered here.
 */
class CoreServicesSurfaceTest {

    @Test
    void pluginsGetCoreServicesNotTheWholeComponent() throws NoSuchMethodException {
        assertEquals(CoreServices.class, Core.class.getMethod("getServices").getReturnType());
    }
}
