package me.mykindos.betterpvp.core.item.component.impl.socketables;

import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SocketablesModuleTest {

    @Test
    void everySocketableIsListed() {
        assertEquals(found(Socketable.class), listed(Socketable.class));
    }

    @Test
    void everySocketableItemIsListed() {
        assertEquals(found(SocketableItem.class), listed(SocketableItem.class));
    }

    @Test
    void everySocketableHandlerIsListed() {
        assertEquals(found(Listener.class), listed(Listener.class));
    }

    private static Set<String> found(Class<?> base) {
        return new Reflections(SocketablesModule.class.getPackageName()).getSubTypesOf(base).stream()
                .filter(type -> !type.isInterface() && !Modifier.isAbstract(type.getModifiers()))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    // The classes the module binds into the set of the given type
    private static Set<String> listed(Class<?> boundType) {
        return Arrays.stream(SocketablesModule.class.getDeclaredMethods())
                .filter(method -> !method.isSynthetic() && method.getReturnType() == boundType)
                .map(method -> method.getParameterTypes()[0].getName())
                .collect(Collectors.toCollection(TreeSet::new));
    }

}
