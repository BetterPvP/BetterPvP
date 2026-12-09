package me.mykindos.betterpvp.core.world.logger;

import me.mykindos.betterpvp.core.world.logger.formatters.WorldLogFormatter;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Modifier;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorldLogHandlerTest {

    @Test
    void everyWorldLogFormatterIsListed() {
        final Set<String> found = new Reflections("me.mykindos.betterpvp.core.world.logger").getSubTypesOf(WorldLogFormatter.class).stream()
                .filter(type -> !type.isInterface() && !Modifier.isAbstract(type.getModifiers()) && !type.isEnum())
                .filter(type -> !type.isAnnotationPresent(Deprecated.class))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> listed = WorldLogHandler.FORMATTERS.stream()
                .map(supplier -> supplier.get().getClass().getName())
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, listed);
    }

}
