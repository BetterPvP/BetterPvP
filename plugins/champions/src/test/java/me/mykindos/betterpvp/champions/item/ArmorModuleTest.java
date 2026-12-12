package me.mykindos.betterpvp.champions.item;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ArmorModuleTest {

    @Test
    void everyArmourPieceIsBound() throws URISyntaxException {
        final File dir = new File(Objects.requireNonNull(ArmorModule.class.getResource("ArmorModule.class")).toURI())
                .getParentFile();
        final Set<String> found = Arrays.stream(Objects.requireNonNull(dir.list()))
                .filter(name -> name.matches("[A-Za-z]+(Helmet|Chestplate|Leggings|Boots)[.]class"))
                .map(name -> name.substring(0, name.length() - ".class".length()))
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> bound = Arrays.stream(ArmorModule.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(RoleArmor.class))
                .map(method -> method.getParameterTypes()[0].getSimpleName())
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, bound);
    }

}
