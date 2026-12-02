package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.access.ItemAccessFeature;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.listener.CommandDispatchFeature;
import me.mykindos.betterpvp.core.cooldowns.CooldownsFeature;
import me.mykindos.betterpvp.core.energy.EnergyFeature;
import me.mykindos.betterpvp.core.exceptions.ExceptionReportsFeature;
import me.mykindos.betterpvp.core.framework.metrics.ServerMetricsFeature;
import me.mykindos.betterpvp.core.menu.MenusFeature;
import me.mykindos.betterpvp.core.playerstate.session.PlayerHandoffFeature;
import me.mykindos.betterpvp.core.resourcepack.ResourcePacksFeature;
import me.mykindos.betterpvp.core.scheduler.TaskSchedulerFeature;
import me.mykindos.betterpvp.core.settings.SettingsFeature;
import me.mykindos.betterpvp.core.stats.LeaderboardsFeature;
import me.mykindos.betterpvp.core.tracking.ActivityTrackingFeature;
import me.mykindos.betterpvp.core.trade.TradingFeature;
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
 * Core's small areas each have one feature, and nothing scans their packages for listeners or commands. Each one in an
 * area has to be a constructor parameter of the feature, or of a command the feature takes, to be built at all.
 */
class AreaFeaturesTest {

    @ParameterizedTest
    @ValueSource(classes = {ActivityTrackingFeature.class, CommandDispatchFeature.class, CooldownsFeature.class,
            EnergyFeature.class, ExceptionReportsFeature.class, ItemAccessFeature.class, LeaderboardsFeature.class,
            MenusFeature.class, PlayerHandoffFeature.class, ResourcePacksFeature.class, ServerMetricsFeature.class,
            SettingsFeature.class, TaskSchedulerFeature.class, TradingFeature.class})
    void theFeatureBuildsEveryListenerAndCommandInItsArea(Class<?> feature) {
        final String pkg = feature.getPackageName();
        final Reflections reflections = new Reflections(pkg);
        final Set<String> found = Stream.of(Listener.class, Command.class)
                .flatMap(type -> reflections.getSubTypesOf(type).stream())
                .filter(type -> type.getPackageName().startsWith(pkg))
                .filter(type -> !Modifier.isAbstract(type.getModifiers()) && !type.isInterface())
                .filter(type -> !type.isAnonymousClass())
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> built = parameters(feature)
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
