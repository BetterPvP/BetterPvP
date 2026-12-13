package me.mykindos.betterpvp.core.item.impl.cannon.ammo;

import dagger.Binds;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CannonAmmoModuleTest {

    @Test
    void everyKindOfAmmoIsInTheSet() {
        final Set<Class<?>> listed = Arrays.stream(CannonAmmoModule.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(Binds.class))
                .map(method -> method.getParameterTypes()[0])
                .collect(Collectors.toSet());
        final Set<Class<?>> found = new Reflections(CannonAmmo.class.getPackageName()).getSubTypesOf(CannonAmmo.class)
                .stream()
                .filter(type -> !type.isInterface() && !Modifier.isAbstract(type.getModifiers()))
                .collect(Collectors.toSet());
        assertEquals(found, listed);
    }

}
