package me.mykindos.betterpvp.core.framework;

import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.release.ReleaseWatchFeature;
import me.mykindos.betterpvp.core.framework.server.ServerMessagesFeature;
import org.bukkit.event.Listener;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.reflections.Reflections;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The release watch and server messages each have one feature, and nothing scans their packages for listeners or
 * commands. Each one in a package has to be a constructor parameter of the feature, or of a command the feature
 * takes, to be built at all.
 */
class NetworkFrameworkFeaturesTest {

    @ParameterizedTest
    @ValueSource(classes = {ReleaseWatchFeature.class, ServerMessagesFeature.class})
    void theFeatureBuildsEveryListenerAndCommandInItsPackage(Class<?> feature) {
        final String pkg = feature.getPackageName();
        final Reflections reflections = new Reflections(pkg);
        final Set<String> found = Stream.of(Listener.class, Command.class)
                .flatMap(type -> reflections.getSubTypesOf(type).stream())
                .filter(type -> type.getPackageName().startsWith(pkg))
                .filter(type -> !Modifier.isAbstract(type.getModifiers()) && !type.isInterface())
                .filter(type -> !type.isAnonymousClass())
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> built = commandTree(feature)
                .filter(type -> Listener.class.isAssignableFrom(type) || Command.class.isAssignableFrom(type))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, built);
    }

    /** The feature's parameters, and the sub-commands each command takes, all the way down. */
    private static Stream<Class<?>> commandTree(Class<?> type) {
        return parameters(type).flatMap(parameter -> Command.class.isAssignableFrom(parameter)
                ? Stream.concat(Stream.of(parameter), commandTree(parameter))
                : Stream.of(parameter));
    }

    private static Stream<Class<?>> parameters(Class<?> type) {
        return Arrays.stream(type.getDeclaredConstructors())
                .map(Constructor::getParameterTypes)
                .flatMap(Arrays::stream);
    }

}
