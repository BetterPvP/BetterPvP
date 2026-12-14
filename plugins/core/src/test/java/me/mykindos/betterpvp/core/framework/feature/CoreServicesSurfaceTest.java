package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.interaction.executor.InteractionExecutor;
import me.mykindos.betterpvp.core.interaction.state.InteractionStateManager;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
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

    @Test
    void pluginsGetCoreServicesNotTheWholeComponent() throws NoSuchMethodException {
        assertEquals(CoreServices.class, Core.class.getMethod("getServices").getReturnType());
    }

    @Test
    void theComponentExtendsOnlyCoreServices() {
        assertEquals(Set.of(CoreServices.class), Set.of(CoreComponent.class.getInterfaces()));
    }

    /**
     * A plugin that runs interactions must use core's executor, tracker and state. With its own copies, nothing ticks
     * its running interactions, so a channel never ends and its chain swallows every later input.
     */
    @Test
    void pluginsShareCoresInteractionServices() {
        Set<Class<?>> offered = Arrays.stream(CoreServices.class.getMethods())
                .map(Method::getReturnType)
                .collect(Collectors.toSet());
        for (Class<?> service : Set.of(ActiveInteractionTracker.class, InteractionExecutor.class,
                InteractionStateManager.class)) {
            assertEquals(true, offered.contains(service), service.getSimpleName() + " is not in CoreServices");
        }
    }

    /**
     * Every provision the component adds to {@link CoreServices} is one {@code Core} calls. Anything else Dagger builds
     * on its own, so a provision nobody calls is dead weight that looks like a dependency.
     */
    @Test
    void everyProvisionBeyondCoreServicesIsOneCoreCalls() throws IOException {
        String core = Files.readString(Path.of("src/main/java/me/mykindos/betterpvp/core/Core.java"));
        Set<String> uncalled = Arrays.stream(CoreComponent.class.getDeclaredMethods())
                .map(Method::getName)
                .filter(name -> !core.contains("services." + name + "()"))
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(Set.of(), uncalled);
    }

    /**
     * A plugin registers its socketables with core's registry. With its own copy, items holding them load with them as
     * unknown runes, and the pedestal never offers to socket them.
     */
    @Test
    void pluginsShareCoresSocketableRegistry() throws NoSuchMethodException {
        assertEquals(SocketableRegistry.class, CoreServices.class.getMethod("socketableRegistry").getReturnType());
    }
}
