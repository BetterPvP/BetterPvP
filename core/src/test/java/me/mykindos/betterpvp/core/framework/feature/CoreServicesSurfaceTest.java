package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.Core;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Plugins reach core through {@link CoreServices} only. Core's own provisions stay with Core, so a plugin that needs
 * one has to ask for it to be offered here.
 */
class CoreServicesSurfaceTest {

    private static final Path CORE_SOURCE = Path.of("src/main/java/me/mykindos/betterpvp/core/Core.java");

    @Test
    void pluginsGetCoreServicesNotTheWholeComponent() throws NoSuchMethodException {
        assertEquals(CoreServices.class, Core.class.getMethod("getServices").getReturnType());
    }

    @Test
    void theComponentExtendsOnlyCoreServices() {
        assertEquals(Set.of(CoreServices.class), Set.of(CoreComponent.class.getInterfaces()));
    }

    /**
     * Every provision the component adds to {@link CoreServices} is one {@code Core} calls. Anything else Dagger builds
     * on its own, so a provision nobody calls is dead weight that looks like a dependency.
     */
    @Test
    void everyProvisionBeyondCoreServicesIsOneCoreCalls() throws IOException {
        String core = Files.readString(CORE_SOURCE);
        Set<String> uncalled = Arrays.stream(CoreComponent.class.getDeclaredMethods())
                .map(Method::getName)
                .filter(name -> !core.contains("services." + name + "()"))
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(Set.of(), uncalled);
    }
}
