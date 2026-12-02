package me.mykindos.betterpvp.core.tips;

import me.mykindos.betterpvp.core.command.Command;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TipsFeatureTest {

    /** Nothing scans for tips, tip listeners or tip commands, so one left out of the feature never runs. */
    @Test
    void theFeatureBuildsEveryTipListenerAndCommandInTheTipPackages() {
        final Reflections reflections = new Reflections("me.mykindos.betterpvp.core.tips",
                "me.mykindos.betterpvp.core.coretips");
        final Set<String> found = Stream.of(Tip.class, Listener.class, Command.class)
                .flatMap(type -> reflections.getSubTypesOf(type).stream())
                .filter(type -> !Modifier.isAbstract(type.getModifiers()) && !type.isInterface())
                .filter(type -> type.getPackageName().contains(".tips") || type.getPackageName().contains(".coretips"))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> listed = Arrays.stream(TipsFeature.class.getDeclaredConstructors())
                .flatMap(constructor -> Arrays.stream(constructor.getParameterTypes()))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, listed);
    }

}
