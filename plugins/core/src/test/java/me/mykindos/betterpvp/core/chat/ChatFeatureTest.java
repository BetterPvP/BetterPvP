package me.mykindos.betterpvp.core.chat;

import me.mykindos.betterpvp.core.command.Command;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChatFeatureTest {

    /**
     * Nothing scans the chat packages for listeners or commands, so one the feature or a parent command doesn't take
     * never runs.
     */
    @Test
    void theFeatureBuildsEveryChatListenerAndCommand() {
        final String pkg = ChatFeature.class.getPackageName();
        final Reflections reflections = new Reflections(pkg);
        final Set<String> found = Stream.of(Listener.class, Command.class)
                .flatMap(type -> reflections.getSubTypesOf(type).stream())
                .filter(type -> type.getPackageName().startsWith(pkg))
                .filter(type -> !Modifier.isAbstract(type.getModifiers()) && !type.isInterface())
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> built = parameters(ChatFeature.class)
                .flatMap(type -> Stream.concat(Stream.of(type), parameters(type)))
                .filter(type -> Listener.class.isAssignableFrom(type) || Command.class.isAssignableFrom(type))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, built);
    }

    private static Stream<Class<?>> parameters(Class<?> type) {
        return Arrays.stream(type.getDeclaredConstructors())
                .map(Constructor::getParameterTypes)
                .flatMap(Arrays::stream);
    }

}
