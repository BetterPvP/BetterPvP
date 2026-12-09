package me.mykindos.betterpvp.core.item.impl;

import me.mykindos.betterpvp.core.item.ItemKey;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemsModuleTest {

    @Test
    void everyItemInThisPackageIsBound() {
        final String pkg = ItemsModule.class.getPackageName();
        final Set<String> found = new Reflections(pkg).getTypesAnnotatedWith(ItemKey.class).stream()
                .filter(type -> type.getPackageName().equals(pkg) && !Modifier.isAbstract(type.getModifiers()))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> listed = Arrays.stream(ItemsModule.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(CoreItems.class))
                .map(method -> method.getParameterTypes()[0])
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, listed);
    }

}
