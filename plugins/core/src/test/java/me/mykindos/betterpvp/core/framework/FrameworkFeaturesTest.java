package me.mykindos.betterpvp.core.framework;

import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.agones.AgonesFeature;
import me.mykindos.betterpvp.core.framework.blockbreak.BlockBreakFeature;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTaggingFeature;
import me.mykindos.betterpvp.core.framework.chat.ChatCallbacksFeature;
import me.mykindos.betterpvp.core.framework.delayedactions.DelayedActionsFeature;
import me.mykindos.betterpvp.core.framework.display.DisplayEditingFeature;
import me.mykindos.betterpvp.core.framework.economy.CoinsFeature;
import me.mykindos.betterpvp.core.framework.inviting.InvitesFeature;
import me.mykindos.betterpvp.core.framework.patch.RecipeBookPatchFeature;
import me.mykindos.betterpvp.core.framework.statusbar.StatusBarFeature;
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
 * Each of these framework packages has one feature, and nothing scans them for listeners or commands. Each one in a
 * package has to be a constructor parameter of the feature, or of a command the feature takes, to be built at all.
 */
class FrameworkFeaturesTest {

    @ParameterizedTest
    @ValueSource(classes = {AgonesFeature.class, BlockBreakFeature.class, BlockTaggingFeature.class,
            ChatCallbacksFeature.class, CoinsFeature.class, DelayedActionsFeature.class, DisplayEditingFeature.class,
            InvitesFeature.class, RecipeBookPatchFeature.class, StatusBarFeature.class})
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
