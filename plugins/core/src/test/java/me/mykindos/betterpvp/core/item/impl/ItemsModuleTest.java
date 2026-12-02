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
    void everyItemInThisPackageIsListed() {
        final String pkg = ItemsModule.class.getPackageName();
        final Set<String> found = new Reflections(pkg).getTypesAnnotatedWith(ItemKey.class).stream()
                .filter(type -> type.getPackageName().equals(pkg) && !Modifier.isAbstract(type.getModifiers()))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> listed = Arrays.stream(ItemsModule.class.getDeclaredMethods())
                .filter(method -> method.getName().equals("items"))
                .flatMap(method -> Arrays.stream(method.getParameterTypes()))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, listed);
    }

}
