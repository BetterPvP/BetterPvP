package me.mykindos.betterpvp.core.command.commands;

import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.commands.general.GeneralCommandsFeature;
import me.mykindos.betterpvp.core.command.commands.general.ListCommand;
import me.mykindos.betterpvp.core.command.commands.general.PlayerAdminCommand;
import me.mykindos.betterpvp.core.command.commands.qol.QualityOfLifeCommandsFeature;
import me.mykindos.betterpvp.core.command.commands.qol.WorldCommand;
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
 * Nothing scans these packages for commands once their feature takes them, so a command neither the feature nor a
 * parent command builds never registers. A sub-command nested in its parent is built by that parent.
 */
class PlayerCommandsFeaturesTest {

    /** Still scanned and built by Guice, until the world area and cross-server messages move. */
    private static final Set<Class<?>> STILL_ON_GUICE = Set.of(ListCommand.class, PlayerAdminCommand.class,
            WorldCommand.class);

    @ParameterizedTest
    @ValueSource(classes = {GeneralCommandsFeature.class, QualityOfLifeCommandsFeature.class})
    void theFeatureBuildsEveryCommandInItsPackage(Class<?> feature) {
        final String pkg = feature.getPackageName();
        final Set<Class<?>> built = commandTree(feature).collect(Collectors.toSet());
        final Set<String> found = new Reflections(pkg).getSubTypesOf(Command.class).stream()
                .filter(type -> type.getPackageName().equals(pkg))
                .filter(type -> !Modifier.isAbstract(type.getModifiers()) && !type.isAnonymousClass())
                .filter(type -> !STILL_ON_GUICE.contains(type))
                .filter(type -> !built.contains(type.getEnclosingClass()))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, built.stream().filter(Command.class::isAssignableFrom).map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new)));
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
