package me.mykindos.betterpvp.core.item.component.impl.socketables;

import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SocketablesModuleTest {

    @Test
    void everySocketableIsListed() {
        assertEquals(found(Socketable.class), listed("socketables"));
    }

    @Test
    void everySocketableItemIsListed() {
        assertEquals(found(SocketableItem.class), listed("items"));
    }

    @Test
    void everySocketableHandlerIsListed() {
        assertEquals(found(Listener.class), listed("handlers"));
    }

    private static Set<String> found(Class<?> base) {
        return new Reflections(SocketablesModule.class.getPackageName()).getSubTypesOf(base).stream()
                .filter(type -> !type.isInterface() && !Modifier.isAbstract(type.getModifiers()))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> listed(String provider) {
        final Method method = Arrays.stream(SocketablesModule.class.getDeclaredMethods())
                .filter(candidate -> candidate.getName().equals(provider))
                .findFirst()
                .orElseThrow();
        return Arrays.stream(method.getParameterTypes())
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
    }

}
